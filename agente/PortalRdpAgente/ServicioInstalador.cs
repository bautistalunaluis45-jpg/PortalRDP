using System.Diagnostics;

namespace PortalRdpAgente;

/// <summary>
/// Instala/desinstala el agente como servicio de Windows:
///  - Arranque automático al boot (start=auto), cuenta LocalSystem → no depende de login.
///  - Acciones de recuperación: si el proceso falla, el SCM lo reinicia a los 60 s,
///    indefinidamente (ventana de reinicio del contador: 1 día).
/// Debe ejecutarse desde una consola ELEVADA (administrador).
/// </summary>
internal static class ServicioInstalador
{
    public static int Instalar(string[] args)
    {
        string? portal = Valor(args, "--portal");
        string? token = Valor(args, "--token");
        string? intervalo = Valor(args, "--intervalo");

        if (string.IsNullOrWhiteSpace(portal) || string.IsNullOrWhiteSpace(token))
        {
            Console.WriteLine("Faltan datos.");
            Console.WriteLine("Uso: PortalRdpAgente install --portal <url> --token <token> [--intervalo 30]");
            return 1;
        }

        // 1) Guardar la configuración a nivel de máquina (ProgramData).
        var cfg = Configuracion.Cargar();
        cfg.PortalUrl = portal.Trim();
        cfg.Token = token.Trim();
        if (int.TryParse(intervalo, out int seg) && seg >= 10)
        {
            cfg.IntervaloSegundos = seg;
        }
        try
        {
            cfg.Guardar();
        }
        catch (Exception ex)
        {
            Console.WriteLine("No se pudo guardar la configuración (¿ejecutaste como administrador?): " + ex.Message);
            return 1;
        }

        // 2) Crear/registrar el servicio apuntando a este mismo ejecutable.
        string exe = Environment.ProcessPath ?? "";
        if (string.IsNullOrWhiteSpace(exe))
        {
            Console.WriteLine("No se pudo determinar la ruta del ejecutable.");
            return 1;
        }

        string nombre = Configuracion.NombreServicio;
        Sc($"create {nombre} binPath= \"{exe}\" start= auto DisplayName= \"Vantage - Agente RDP\"");
        Sc($"description {nombre} \"Reporta las sesiones RDP de esta PC al portal Vantage y ejecuta sus ordenes.\"");
        // Reinicio automático ante fallo del proceso.
        Sc($"failure {nombre} reset= 86400 actions= restart/60000/restart/60000/restart/60000");
        Sc($"start {nombre}");

        Console.WriteLine();
        Console.WriteLine("Servicio '" + nombre + "' instalado y arrancado.");
        Console.WriteLine("Config: " + Configuracion.RutaConfig);
        Console.WriteLine("Log:    " + Configuracion.RutaLog);
        return 0;
    }

    public static int Desinstalar()
    {
        string nombre = Configuracion.NombreServicio;
        Sc($"stop {nombre}");
        Sc($"delete {nombre}");
        Console.WriteLine("Servicio '" + nombre + "' detenido y eliminado. (La config en ProgramData se conserva.)");
        return 0;
    }

    private static void Sc(string argumentos)
    {
        var psi = new ProcessStartInfo("sc.exe", argumentos)
        {
            UseShellExecute = false,
            RedirectStandardOutput = true,
            RedirectStandardError = true
        };
        using var p = Process.Start(psi);
        if (p == null)
        {
            Console.WriteLine("No se pudo ejecutar: sc.exe " + argumentos);
            return;
        }
        string salida = p.StandardOutput.ReadToEnd();
        string err = p.StandardError.ReadToEnd();
        p.WaitForExit();
        if (!string.IsNullOrWhiteSpace(salida)) Console.WriteLine(salida.Trim());
        if (!string.IsNullOrWhiteSpace(err)) Console.WriteLine(err.Trim());
    }

    private static string? Valor(string[] args, string clave)
    {
        for (int i = 0; i < args.Length - 1; i++)
        {
            if (string.Equals(args[i], clave, StringComparison.OrdinalIgnoreCase))
            {
                return args[i + 1];
            }
        }
        return null;
    }
}
