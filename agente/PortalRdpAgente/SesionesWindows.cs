using System.Diagnostics;
using System.Net;
using System.Runtime.InteropServices;

namespace PortalRdpAgente;

/// <summary>
/// Lee las sesiones de Windows de esta PC vía la API WTS (como "query user") y
/// las traduce al formato que espera el portal. Solo reporta sesiones con usuario
/// en estado Activa o Desconectada. El idle se obtiene de WTSSessionInfoEx
/// (LastInputTime): para la sesión propia del agente funciona sin privilegios; para
/// otras sesiones Windows exige permiso elevado, así que ahí se reporta 0 (con
/// GetLastInputInfo como respaldo para la sesión propia).
///
/// La IP del cliente sale de WTSClientAddress (fiable para IPv4). Cuando esa API no la da
/// —conexión por IPv6 (limitación conocida) o sesión de consola accedida en remoto— se usa
/// como respaldo la tabla TCP (conexión ESTABLISHED al 3389 desde el rango de Tailscale).
/// </summary>
internal static class SesionesWindows
{
    public static IReadOnlyList<SesionReporte> Leer()
    {
        IntPtr servidor = WTS_CURRENT_SERVER_HANDLE;
        int sesionActual = Process.GetCurrentProcess().SessionId;

        if (!WTSEnumerateSessions(servidor, 0, 1, out IntPtr ppSesiones, out int conteo))
        {
            return new List<SesionReporte>();
        }

        var items = new List<Pendiente>();
        try
        {
            int tam = Marshal.SizeOf<WTS_SESSION_INFO>();
            for (int i = 0; i < conteo; i++)
            {
                IntPtr dir = ppSesiones + i * tam;
                var info = Marshal.PtrToStructure<WTS_SESSION_INFO>(dir);

                string? usuario = ConsultarTexto(servidor, info.SessionId, WTS_INFO_CLASS.WTSUserName);
                if (string.IsNullOrWhiteSpace(usuario))
                {
                    continue; // sesiones de servicio/listen/console sin usuario: se ignoran
                }

                string? estado = MapearEstado((WTS_CONNECTSTATE_CLASS)info.State);
                if (estado == null)
                {
                    continue; // solo Activa/Desconectada
                }

                string? dominio = ConsultarTexto(servidor, info.SessionId, WTS_INFO_CLASS.WTSDomainName);
                string usuarioCompleto = string.IsNullOrWhiteSpace(dominio) ? usuario! : $"{dominio}\\{usuario}";
                // IP del cliente por WTSClientAddress (fiable para IPv4). Null para IPv6 o consola;
                // ese hueco lo rellena AsignarIpPorTcp más abajo.
                string? ip = ConsultarIp(servidor, info.SessionId);
                // Idle real por sesión vía WTSSessionInfoEx (LastInputTime). Para la sesión
                // propia del agente funciona sin privilegios; para otras sesiones Windows exige
                // permiso elevado y devolverá 0. Si fallara en la sesión propia, se cae a
                // GetLastInputInfo.
                int idle = IdleSegundos(servidor, info.SessionId);
                if (idle == 0 && info.SessionId == sesionActual)
                {
                    idle = IdleSegundosSesionActual();
                }

                items.Add(new Pendiente(info.SessionId, estado, usuarioCompleto, ip, idle));
            }
        }
        finally
        {
            WTSFreeMemory(ppSesiones);
        }

        AsignarIpPorTcp(items);

        var resultado = new List<SesionReporte>(items.Count);
        foreach (var it in items)
        {
            resultado.Add(new SesionReporte(
                it.SessionId.ToString(), it.Estado, it.Usuario, it.Ip, it.Idle));
        }
        return resultado;
    }

    /// <summary>Datos de una sesión en construcción; la IP puede completarse por el respaldo TCP.</summary>
    private sealed class Pendiente
    {
        public Pendiente(int sessionId, string estado, string usuario, string? ip, int idle)
        {
            SessionId = sessionId;
            Estado = estado;
            Usuario = usuario;
            Ip = ip;
            Idle = idle;
        }

        public int SessionId { get; }
        public string Estado { get; }
        public string Usuario { get; }
        public string? Ip { get; set; }
        public int Idle { get; }
    }

    /// <summary>
    /// Respaldo cuando WTSClientAddress no dio IP (IPv6, o sesión de consola accedida en remoto):
    /// busca en la tabla TCP las conexiones ESTABLISHED al puerto RDP (3389) con extremo remoto en
    /// el rango de Tailscale. Solo asigna si hay EXACTAMENTE una sesión activa sin IP y EXACTAMENTE
    /// un extremo remoto sin usar; ante cualquier ambigüedad NO toca nada (conserva IP vacía), para
    /// no arriesgar una atribución equivocada. No altera las sesiones que ya resolvieron por IPv4.
    /// </summary>
    private static void AsignarIpPorTcp(List<Pendiente> items)
    {
        var candidatas = items.FindAll(x => x.Ip == null && x.Estado == "ACTIVA");
        if (candidatas.Count != 1)
        {
            return;
        }

        List<string> remotos = RemotosRdpTailscale();
        foreach (var it in items)
        {
            if (it.Ip != null)
            {
                remotos.Remove(it.Ip); // no reutilizar un extremo ya atribuido por WTS
            }
        }
        if (remotos.Count == 1)
        {
            candidatas[0].Ip = remotos[0];
        }
    }

    private static string? MapearEstado(WTS_CONNECTSTATE_CLASS estado) => estado switch
    {
        WTS_CONNECTSTATE_CLASS.WTSActive => "ACTIVA",
        WTS_CONNECTSTATE_CLASS.WTSDisconnected => "DESCONECTADA",
        _ => null
    };

    private static string? ConsultarTexto(IntPtr servidor, int sesion, WTS_INFO_CLASS clase)
    {
        if (WTSQuerySessionInformation(servidor, sesion, clase, out IntPtr buf, out _))
        {
            try { return Marshal.PtrToStringUni(buf); }
            finally { WTSFreeMemory(buf); }
        }
        return null;
    }

    private static string? ConsultarIp(IntPtr servidor, int sesion)
    {
        if (!WTSQuerySessionInformation(servidor, sesion, WTS_INFO_CLASS.WTSClientAddress, out IntPtr buf, out _))
        {
            return null;
        }
        try
        {
            var dir = Marshal.PtrToStructure<WTS_CLIENT_ADDRESS>(buf);
            // AF_INET = 2; los 4 octetos de IPv4 están en Address[2..5].
            if (dir.AddressFamily == 2)
            {
                string ip = $"{dir.Address[2]}.{dir.Address[3]}.{dir.Address[4]}.{dir.Address[5]}";
                return ip == "0.0.0.0" ? null : ip;
            }
            return null;
        }
        finally
        {
            WTSFreeMemory(buf);
        }
    }

    /// <summary>
    /// Segundos de inactividad de la sesión indicada, calculados desde WTSINFOEX
    /// (CurrentTime - LastInputTime, en unidades FILETIME de 100 ns). Devuelve 0 si no
    /// se puede determinar (sesión sin seguimiento de input, o llamador sin privilegios).
    /// </summary>
    private static int IdleSegundos(IntPtr servidor, int sesion)
    {
        if (!WTSQuerySessionInformation(servidor, sesion, WTS_INFO_CLASS.WTSSessionInfoEx,
                out IntPtr buf, out int bytes) || buf == IntPtr.Zero || bytes <= 0)
        {
            return 0;
        }
        try
        {
            var infoEx = Marshal.PtrToStructure<WTSINFOEX>(buf);
            if (infoEx.Level != 1)
            {
                return 0;
            }
            long last = infoEx.Data.LastInputTime;
            long ahora = infoEx.Data.CurrentTime;
            if (last <= 0 || ahora <= 0 || ahora < last)
            {
                return 0;
            }
            long seg = (ahora - last) / 10_000_000L; // FILETIME: 100 ns por tick
            if (seg < 0) seg = 0;
            return seg > int.MaxValue ? int.MaxValue : (int)seg;
        }
        catch
        {
            return 0; // marshalling defensivo: ante cualquier problema, idle 0
        }
        finally
        {
            WTSFreeMemory(buf);
        }
    }

    private static int IdleSegundosSesionActual()
    {
        var lii = new LASTINPUTINFO { cbSize = (uint)Marshal.SizeOf<LASTINPUTINFO>() };
        if (!GetLastInputInfo(ref lii))
        {
            return 0;
        }
        long ms = (uint)Environment.TickCount - lii.dwTime;
        if (ms < 0) ms = 0;
        return (int)(ms / 1000);
    }

    // --- Respaldo por tabla TCP (IPv6 y sesiones de consola en remoto) ---

    private const int AF_INET = 2;
    private const int AF_INET6 = 23;
    private const int MIB_TCP_STATE_ESTAB = 5;
    private const int TCP_TABLE_OWNER_PID_ALL = 5;
    private const int PUERTO_RDP = 3389;
    // Prefijo del rango IPv6 de Tailscale (fd7a:115c:a1e0::/48).
    private static readonly byte[] PREFIJO_TAILSCALE_V6 = { 0xfd, 0x7a, 0x11, 0x5c, 0xa1, 0xe0 };

    /// <summary>IPs remotas (v4 y v6, en rango Tailscale) con conexión ESTABLISHED al 3389.</summary>
    private static List<string> RemotosRdpTailscale()
    {
        var remotos = new List<string>();
        try { AgregarRemotosV4(remotos); } catch { /* best-effort: ante fallo, lo que haya */ }
        try { AgregarRemotosV6(remotos); } catch { /* best-effort */ }
        return remotos;
    }

    private static void AgregarRemotosV4(List<string> remotos)
    {
        int size = 0;
        GetExtendedTcpTable(IntPtr.Zero, ref size, false, AF_INET, TCP_TABLE_OWNER_PID_ALL, 0);
        if (size <= 0) return;
        IntPtr buf = Marshal.AllocHGlobal(size);
        try
        {
            if (GetExtendedTcpTable(buf, ref size, false, AF_INET, TCP_TABLE_OWNER_PID_ALL, 0) != 0) return;
            int n = Marshal.ReadInt32(buf); // dwNumEntries
            int rowSize = Marshal.SizeOf<MIB_TCPROW_OWNER_PID>();
            for (int i = 0; i < n; i++)
            {
                var row = Marshal.PtrToStructure<MIB_TCPROW_OWNER_PID>(buf + 4 + i * rowSize);
                if (row.dwState != MIB_TCP_STATE_ESTAB) continue;
                if (PuertoDesde(row.dwLocalPort) != PUERTO_RDP) continue;
                byte[] b = BitConverter.GetBytes(row.dwRemoteAddr); // orden de red = octetos a.b.c.d
                if (b[0] != 100 || b[1] < 64 || b[1] > 127) continue; // 100.64.0.0/10
                remotos.Add($"{b[0]}.{b[1]}.{b[2]}.{b[3]}");
            }
        }
        finally { Marshal.FreeHGlobal(buf); }
    }

    private static void AgregarRemotosV6(List<string> remotos)
    {
        int size = 0;
        GetExtendedTcpTable(IntPtr.Zero, ref size, false, AF_INET6, TCP_TABLE_OWNER_PID_ALL, 0);
        if (size <= 0) return;
        IntPtr buf = Marshal.AllocHGlobal(size);
        try
        {
            if (GetExtendedTcpTable(buf, ref size, false, AF_INET6, TCP_TABLE_OWNER_PID_ALL, 0) != 0) return;
            int n = Marshal.ReadInt32(buf);
            int rowSize = Marshal.SizeOf<MIB_TCP6ROW_OWNER_PID>();
            for (int i = 0; i < n; i++)
            {
                var row = Marshal.PtrToStructure<MIB_TCP6ROW_OWNER_PID>(buf + 4 + i * rowSize);
                if (row.dwState != MIB_TCP_STATE_ESTAB) continue;
                if (PuertoDesde(row.dwLocalPort) != PUERTO_RDP) continue;
                byte[] a = row.ucRemoteAddr;
                if (a == null || a.Length < PREFIJO_TAILSCALE_V6.Length) continue;
                bool esTailscale = true;
                for (int k = 0; k < PREFIJO_TAILSCALE_V6.Length; k++)
                {
                    if (a[k] != PREFIJO_TAILSCALE_V6[k]) { esTailscale = false; break; }
                }
                if (!esTailscale) continue;
                remotos.Add(new IPAddress(a).ToString());
            }
        }
        finally { Marshal.FreeHGlobal(buf); }
    }

    /// <summary>Puerto desde el campo DWORD (los 16 bits bajos vienen en orden de red).</summary>
    private static int PuertoDesde(uint dwPort)
    {
        return (int)(((dwPort & 0xFF) << 8) | ((dwPort >> 8) & 0xFF));
    }

    // --- P/Invoke ---

    private static readonly IntPtr WTS_CURRENT_SERVER_HANDLE = IntPtr.Zero;

    private enum WTS_INFO_CLASS
    {
        WTSUserName = 5,
        WTSDomainName = 7,
        WTSConnectState = 8,
        WTSClientAddress = 14,
        WTSSessionInfoEx = 25
    }

    private enum WTS_CONNECTSTATE_CLASS
    {
        WTSActive = 0,
        WTSConnected = 1,
        WTSConnectQuery = 2,
        WTSShadow = 3,
        WTSDisconnected = 4,
        WTSIdle = 5,
        WTSListen = 6,
        WTSReset = 7,
        WTSDown = 8,
        WTSInit = 9
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct WTS_SESSION_INFO
    {
        public int SessionId;
        public IntPtr pWinStationName;
        public int State;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct WTS_CLIENT_ADDRESS
    {
        public int AddressFamily;
        [MarshalAs(UnmanagedType.ByValArray, SizeConst = 20)]
        public byte[] Address;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct LASTINPUTINFO
    {
        public uint cbSize;
        public uint dwTime;
    }

    // WTSINFOEX / WTSINFOEX_LEVEL1 (devueltos por WTSQuerySessionInformation con
    // WTSSessionInfoEx). Los LARGE_INTEGER van como long; las cadenas como arrays fijos de
    // WCHAR (WINSTATIONNAME=32, USERNAME=20, DOMAINNAME=17, cada uno +1 por el terminador).
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct WTSINFOEX
    {
        public int Level;
        public WTSINFOEX_LEVEL1 Data;
    }

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct WTSINFOEX_LEVEL1
    {
        public int SessionId;
        public int SessionState;
        public int SessionFlags;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 33)] public string WinStationName;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 21)] public string UserName;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 18)] public string DomainName;
        public long LogonTime;
        public long ConnectTime;
        public long DisconnectTime;
        public long LastInputTime;
        public long CurrentTime;
        public uint IncomingBytes;
        public uint OutgoingBytes;
        public uint IncomingFrames;
        public uint OutgoingFrames;
        public uint IncomingCompressedBytes;
        public uint OutgoingCompressedBytes;
    }

    [DllImport("wtsapi32.dll", SetLastError = true)]
    private static extern bool WTSEnumerateSessions(IntPtr hServer, int reserved, int version,
        out IntPtr ppSessionInfo, out int pCount);

    [DllImport("wtsapi32.dll")]
    private static extern void WTSFreeMemory(IntPtr pMemory);

    [DllImport("wtsapi32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    private static extern bool WTSQuerySessionInformation(IntPtr hServer, int sessionId,
        WTS_INFO_CLASS wtsInfoClass, out IntPtr ppBuffer, out int pBytesReturned);

    [DllImport("user32.dll")]
    private static extern bool GetLastInputInfo(ref LASTINPUTINFO plii);

    // Tabla TCP (iphlpapi). TCP_TABLE_OWNER_PID_ALL → MIB_TCP(6)TABLE_OWNER_PID:
    // DWORD dwNumEntries seguido del arreglo de filas. Los campos de dirección y puerto
    // vienen en orden de red.
    [StructLayout(LayoutKind.Sequential)]
    private struct MIB_TCPROW_OWNER_PID
    {
        public uint dwState;
        public uint dwLocalAddr;
        public uint dwLocalPort;
        public uint dwRemoteAddr;
        public uint dwRemotePort;
        public uint dwOwningPid;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct MIB_TCP6ROW_OWNER_PID
    {
        [MarshalAs(UnmanagedType.ByValArray, SizeConst = 16)] public byte[] ucLocalAddr;
        public uint dwLocalScopeId;
        public uint dwLocalPort;
        [MarshalAs(UnmanagedType.ByValArray, SizeConst = 16)] public byte[] ucRemoteAddr;
        public uint dwRemoteScopeId;
        public uint dwRemotePort;
        public uint dwState;
        public uint dwOwningPid;
    }

    [DllImport("iphlpapi.dll", SetLastError = true)]
    private static extern uint GetExtendedTcpTable(IntPtr pTcpTable, ref int pdwSize, bool bOrder,
        int ulAf, int tableClass, int reserved);
}
