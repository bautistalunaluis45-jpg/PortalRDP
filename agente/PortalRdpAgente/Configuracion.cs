using System.Text.Json;

namespace PortalRdpAgente;

/// <summary>
/// Configuración del agente (servicio de Windows). Se guarda a NIVEL DE MÁQUINA en
/// C:\ProgramData\PortalRdpAgente\config.json para que el servicio (cuenta LocalSystem)
/// la lea sin depender del perfil de ningún usuario. El arranque con Windows ya no se
/// gestiona aquí: lo hace el propio servicio (start=auto), ver <see cref="ServicioInstalador"/>.
/// </summary>
internal sealed class Configuracion
{
    public string PortalUrl { get; set; } = "";
    public string Token { get; set; } = "";
    public int IntervaloSegundos { get; set; } = 30;

    /// <summary>Nombre del servicio de Windows (clave en el SCM).</summary>
    public const string NombreServicio = "PortalRdpAgente";

    private static string Carpeta =>
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData), "PortalRdpAgente");

    public static string RutaConfig => Path.Combine(Carpeta, "config.json");
    public static string RutaLog => Path.Combine(Carpeta, "agente.log");

    public static Configuracion Cargar()
    {
        try
        {
            if (File.Exists(RutaConfig))
            {
                var cfg = JsonSerializer.Deserialize<Configuracion>(File.ReadAllText(RutaConfig));
                if (cfg != null)
                {
                    if (cfg.IntervaloSegundos < 10) cfg.IntervaloSegundos = 30;
                    return cfg;
                }
            }
        }
        catch
        {
            // config corrupta o ilegible: se usa una vacía (el servicio registrará "sin configurar")
        }
        return new Configuracion();
    }

    public void Guardar()
    {
        Directory.CreateDirectory(Carpeta);
        File.WriteAllText(RutaConfig, JsonSerializer.Serialize(this, new JsonSerializerOptions { WriteIndented = true }));
    }

    public bool EstaConfigurado => !string.IsNullOrWhiteSpace(PortalUrl) && !string.IsNullOrWhiteSpace(Token);
}
