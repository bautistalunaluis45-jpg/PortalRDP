# Vantage — enlaces importantes

Todo el portal corre detrás de Tailscale: para abrir cualquiera de estos enlaces
el equipo debe estar conectado a la red privada de la empresa.

## Enlace principal

- **Portal:** <https://vantage.healthcarepi.com>

  Es la dirección que se pega en el helper al instalarlo y la puerta de entrada a
  todo lo demás (requiere iniciar sesión con Google, salvo las descargas públicas).

  > El nombre anterior <https://serverhcpi.tailb40f15.ts.net> **sigue funcionando en
  > paralelo** (mismo portal), por si quedaron agentes/helpers configurados con él.

## Descargar el agente (sin iniciar sesión)

Para instalar en las PCs destino. **No requiere login**, pensado para equipos que
todavía no tienen sesión en el portal:

- **Agente para Windows:** <https://vantage.healthcarepi.com/descargas/agente>
  (equivalente: <https://vantage.healthcarepi.com/api/agente/descargar>)

> Si responde 404, el ejecutable aún no está publicado en el servidor: hay que
> fijar la ruta del `.exe` en la variable `PORTAL_AGENTE_ARCHIVO` (propiedad
> `portal.agente.archivo`).

## Otros enlaces útiles (requieren login)

- **Descargar el helper (Vantage):** <https://vantage.healthcarepi.com/web/helper/descargar>
  — se instala una vez por usuario en el equipo del operador.
- **Guía de instalación del helper:** <https://vantage.healthcarepi.com/web/ayuda>
- **Iniciar sesión:** <https://vantage.healthcarepi.com/login>
- **Descargar el agente (vía panel admin):** <https://vantage.healthcarepi.com/web/admin/computadoras/agente/descargar>
  — misma descarga que la pública de arriba, pero accesible solo para admins desde el portal.
