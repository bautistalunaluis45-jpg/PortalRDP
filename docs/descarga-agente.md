# Descargar e instalar el agente (Vantage)

El agente **Vantage** es una app de bandeja (ícono junto al reloj) que reporta al
portal las sesiones de la PC. Es un `.exe` autocontenido (no necesita instalar .NET)
y se instala **sin permisos de administrador**.

> Los enlaces canónicos están en [`enlaces.md`](enlaces.md). Este documento añade los
> pasos de instalación en la PC y la operación del lado servidor.

## Descarga sin iniciar sesión

Hay **dos URLs públicas** que sirven el mismo instalador **sin login** (pensadas para
instalar el agente en una PC que todavía no tiene sesión en el portal). El acceso ya
queda limitado por la red privada de **Tailscale**: la PC debe estar en el tailnet.

| URL | Notas |
|-----|-------|
| `https://vantage.healthcarepi.com/descargas/agente` | Ruta web pública (`/descargas/**` es `permitAll`). **Recomendada** para pegar en el navegador de la PC destino. |
| `https://vantage.healthcarepi.com/api/agente/descargar` | Misma descarga vía la API del agente (`/api/agente/**` es `permitAll`, sin sesión ni CSRF). Útil para scripts/`curl`. |

El nombre anterior `https://serverhcpi.tailb40f15.ts.net` sigue funcionando en paralelo
(mismo portal). Ambas rutas devuelven el `.exe` como `attachment`
(`PortalRdpAgente.exe`), o **404** si el binario aún no está publicado.

```powershell
# Windows (PowerShell), en la PC destino:
curl.exe -L -o PortalRdpAgente.exe https://vantage.healthcarepi.com/descargas/agente
```

> También se puede descargar desde el **detalle de cada computadora** en el portal
> (botón «Descargar agente»), pero esa ruta **requiere sesión de administrador**.
> Las dos URLs de arriba son las que **no** piden login.

## Instalar en la PC

1. Asegúrate de que la PC está en el **tailnet** (Tailscale conectado).
2. Descarga `PortalRdpAgente.exe` con una de las URLs de arriba y **ejecútalo**.
3. En el primer arranque, pega:
   - **URL del portal**: `https://vantage.healthcarepi.com`
   - **Token** de esa PC (se obtiene/regenera en el detalle de la computadora en el
     portal; se muestra una sola vez).
4. En el menú del ícono de la bandeja, activa **«Iniciar con Windows»** para que
   arranque al iniciar sesión.

Para quitarlo: **Salir** desde el menú del ícono y desactivar «Iniciar con Windows».

> **Nota operativa:** al ser app de bandeja, el agente arranca cuando un usuario
> inicia sesión en Windows. Si una PC se reinicia sin que nadie entre, el agente no
> corre hasta que alguien inicie sesión (p. ej. entrando por RDP).

## Del lado del servidor

- El binario servido es el de la propiedad `portal.agente.archivo`
  (variable de entorno **`PORTAL_AGENTE_ARCHIVO`**). En el despliegue actual apunta a
  `/app/agente-publicado/PortalRdpAgente.exe`.
- Ese directorio está **montado como volumen** en el contenedor del portal, así que
  **reemplazar el `.exe` en `agente-publicado/` basta** para actualizar la descarga:
  no hace falta reconstruir la imagen ni reiniciar el portal.
- Controladores: `DescargaAgenteController` (`/descargas/agente`) y
  `AgenteController#descargar` (`/api/agente/descargar`). Reglas `permitAll` en
  `AutorizacionWeb` (`/descargas/**`) y `SeguridadApiAgenteConfig` (`/api/agente/**`).

### Republicar el `.exe`

Compilar en Windows, o en Linux con el contenedor SDK y targeting de Windows:

```bash
docker run --rm -v "$PWD/agente/PortalRdpAgente":/src -w /src \
  mcr.microsoft.com/dotnet/sdk:10.0 \
  dotnet publish -c Release -p:EnableWindowsTargeting=true
cp agente/PortalRdpAgente/bin/Release/net10.0-windows/win-x64/publish/PortalRdpAgente.exe \
   agente-publicado/PortalRdpAgente.exe
```

El `.csproj` ya produce un **single-file autocontenido** (`win-x64`, `PublishSingleFile`,
`SelfContained`), así que la PC destino no necesita tener .NET instalado.
