using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;

namespace PortalRdpAgente;

/// <summary>
/// Núcleo del servicio: cada N segundos lee las sesiones de la PC (API WTS) y las
/// reporta al portal (latido), y ejecuta las órdenes pendientes que trae la respuesta.
///
/// Resiliencia (objetivo: que el agente NUNCA se quede caído):
///  - Corre como servicio LocalSystem → sobrevive a logoff y a reinicios sin que nadie
///    inicie sesión (lo arranca el SCM al boot).
///  - Cada iteración va en su propio try/catch: ningún error (red, portal caído, WTS)
///    detiene el bucle; en el siguiente ciclo se reintenta solo.
///  - Tope duro por ciclo (CancelAfter): aunque una llamada se cuelgue, el ciclo no se
///    queda atascado y el servicio sigue vivo y latiendo.
///  - Si el proceso llegara a morir, el SCM lo reinicia (acciones de recuperación que
///    fija <see cref="ServicioInstalador"/>).
/// </summary>
internal sealed class AgenteWorker : BackgroundService
{
    private readonly ILogger<AgenteWorker> _log;

    public AgenteWorker(ILogger<AgenteWorker> log) => _log = log;

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        Registrar("Agente iniciado (servicio).");
        int intervalo = 30;

        while (!stoppingToken.IsCancellationRequested)
        {
            try
            {
                intervalo = await UnCicloAsync(stoppingToken);
            }
            catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
            {
                break;
            }
            catch (Exception ex)
            {
                Registrar("Error en el ciclo de latido: " + ex.Message);
            }

            try
            {
                await Task.Delay(TimeSpan.FromSeconds(Math.Max(10, intervalo)), stoppingToken);
            }
            catch (OperationCanceledException)
            {
                break;
            }
        }

        Registrar("Agente detenido.");
    }

    /// <summary>Un ciclo de latido. Devuelve el intervalo (segundos) hasta el próximo.</summary>
    private async Task<int> UnCicloAsync(CancellationToken ct)
    {
        // Se relee la config en cada ciclo: si en el portal se (re)genera el token, basta
        // reescribir config.json; el servicio lo toma sin reinstalar ni reiniciar.
        var cfg = Configuracion.Cargar();
        if (!cfg.EstaConfigurado)
        {
            Registrar("Sin configurar: falta portal o token en " + Configuracion.RutaConfig + ".");
            return cfg.IntervaloSegundos;
        }

        var sesiones = SesionesWindows.Leer();

        // Tope duro por ciclo: aunque la red o WTS se cuelguen, el ciclo no se atasca.
        using var cts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        cts.CancelAfter(TimeSpan.FromSeconds(30));

        var cliente = new PortalCliente(cfg);
        var resp = await cliente.EnviarLatidoAsync(sesiones, cts.Token);
        if (resp == null)
        {
            Registrar("El portal rechazó el latido (revisa el token de esta PC).");
            return cfg.IntervaloSegundos;
        }

        if (resp.Ordenes is { Count: > 0 })
        {
            foreach (var orden in resp.Ordenes)
            {
                var r = OrdenesEjecutor.Ejecutar(orden);
                await cliente.EnviarResultadoOrdenAsync(orden.Id, r.Ok, r.Detalle, cts.Token);
                Registrar((r.Ok ? "Orden ejecutada: " : "Orden fallida: ") + r.Detalle);
            }
        }

        return cfg.IntervaloSegundos;
    }

    /// <summary>Log al Event Log (vía ILogger del servicio) y a un archivo en ProgramData.</summary>
    private void Registrar(string mensaje)
    {
        _log.LogInformation("{Mensaje}", mensaje);
        try
        {
            Directory.CreateDirectory(Path.GetDirectoryName(Configuracion.RutaLog)!);
            File.AppendAllText(Configuracion.RutaLog,
                DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + "  " + mensaje + Environment.NewLine);
        }
        catch
        {
            // el log a archivo es best-effort; el Event Log ya quedó registrado
        }
    }
}
