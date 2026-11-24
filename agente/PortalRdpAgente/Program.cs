using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;

namespace PortalRdpAgente;

internal static class Program
{
    private static async Task<int> Main(string[] args)
    {
        // Comandos de administración (se ejecutan interactivamente, requieren admin).
        if (args.Length > 0)
        {
            switch (args[0].ToLowerInvariant())
            {
                case "install":
                    return ServicioInstalador.Instalar(args);
                case "uninstall":
                    return ServicioInstalador.Desinstalar();
                case "run":
                    break; // ejecutar en primer plano (depuración); abajo arranca el host
                default:
                    Console.WriteLine("Agente Vantage — uso:");
                    Console.WriteLine("  PortalRdpAgente install --portal <url> --token <token> [--intervalo 30]");
                    Console.WriteLine("  PortalRdpAgente uninstall");
                    Console.WriteLine("  PortalRdpAgente run           (ejecuta en consola para depurar)");
                    return 1;
            }
        }

        // Ejecución como servicio de Windows (lanzado por el SCM) o en consola con 'run'.
        var builder = Host.CreateApplicationBuilder(args);
        builder.Services.AddWindowsService(o => o.ServiceName = Configuracion.NombreServicio);
        builder.Services.AddHostedService<AgenteWorker>();
        await builder.Build().RunAsync();
        return 0;
    }
}
