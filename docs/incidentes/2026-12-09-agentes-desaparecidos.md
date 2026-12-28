# Incidente 2026-12-09 — Desaparición masiva de agentes (servicio + datos borrados)

**Estado:** causa raíz NO confirmada. Recuperación en curso vía reinstalación. Pendiente investigar qué borra el agente.

## Síntoma

En la mañana del 2026-12-09, ~16 computadoras aparecían como "sin conexión" en el portal
(sin `ultimo_latido` reciente). No era un apagado nocturno normal: las PCs estaban encendidas
(se pudo entrar por RDP) pero el agente no latía.

Las caídas fueron **escalonadas** durante la madrugada (primera 2026-12-08 23:03, última 09:30).

## Hallazgos de diagnóstico (máquina de referencia: IT-06)

- **Servicio `PortalRdpAgente` NO existe** (`sc query` → ERROR 1060) y la carpeta
  `C:\ProgramData\PortalRdpAgente\` (config + log) **tampoco existe**. Borrado total.
  - Nota: el `uninstall` propio del agente CONSERVA la config en ProgramData
    (`ServicioInstalador.cs:72`). Aquí no quedó nada → no fue el desinstalador normal.
- **Descartado: Microsoft Defender.** `Get-MpThreat`/`Get-MpThreatDetection` vacíos.
  Los eventos 1116/1117 son del 2026-08-23 y sobre **ngrok** (`Trojan:Win32/Suschil!rfn`,
  `Kepavll!rfn`) en `C:\Users\Admin\Downloads` y WinGet — nada que ver con el agente.
- **Descartado: reversión de imagen / Deep Freeze / VDI.** Portátil físico Dell Latitude 5420,
  en **WORKGROUP** (sin dominio). Sin software de congelado. Arrancó 02:37 (doble reinicio
  02:30–02:37, patrón de Windows Update) pero el agente siguió latiendo hasta las 09:30 →
  la muerte NO coincidió con un reinicio.
- **Descartado: crash del proceso.** El worker captura toda excepción por ciclo
  (`AgenteWorker.cs:31-54`); además el SCM relanza el proceso ante fallo
  (`ServicioInstalador.cs:57`). Un crash no explica servicio + carpeta borrados.
- **Splashtop NO estuvo activo a la hora de la muerte.** Splashtop Remote Service corre y es
  nuestro (equipo de IT lo usa para administrar la flota WORKGROUP), pero `agent_log.txt`
  se escribió por última vez a las 08:17, sin actividad a las 09:30. Enrolamiento sin dueño
  visible en registro (Streamer suelto, no consola MSP con despliegue central).
- Log del sistema entre 09:20–09:40: sin eventos de control de servicio. PowerShell 4104:
  sin scripts de borrado detectados.

## Hipótesis viva (sin confirmar)

Algo **local y por-máquina** borró servicio + carpeta ~a la hora de cada muerte, sin sesión
remota en vivo y sin dejar rastro en el log del sistema. Candidatos a revisar:

- **Tarea programada** desplegada en la flota que ejecuta `sc delete PortalRdpAgente` +
  borra `C:\ProgramData\PortalRdpAgente` (el escalonado encaja si dispara por evento:
  arranque/logon, no a hora fija).
- Script empujado por Splashtop fuera de la ventana de log revisada.
- Acción manual de un operador por Splashtop.

### Forense pendiente (correr en una caída ANTES de reinstalarla, p. ej. CA-06/CA-07)

```powershell
# Prefetch: hora de última ejecución de sc.exe / agente / instaladores
Get-ChildItem C:\Windows\Prefetch\*.pf |
  Where-Object { $_.Name -match 'PORTALRDP|^SC\.EXE|MSIEXEC|UNINSTALL|CMD\.EXE|POWERSHELL|PWSH|RUNDLL' } |
  Sort-Object LastWriteTime -Desc | Select Name, LastWriteTime

# Tareas programadas que toquen el agente
Get-ScheduledTask | ForEach-Object {
  $a = ($_.Actions | ForEach-Object { "$($_.Execute) $($_.Arguments)" }) -join ' | '
  if ($a -match 'PortalRdp|sc .*delete|ProgramData|uninstall|Remove-Service') {
    [pscustomobject]@{ Task=$_.TaskName; Path=$_.TaskPath; Accion=$a } }
} | Format-List

# Splashtop (.txt) sesiones/comandos del día
Select-String -Path 'C:\Program Files (x86)\Splashtop\Splashtop Remote\Server\log\*.txt' `
  -Pattern 'session|connect|command|file transfer|2026-12-09'
```

## Hallazgo de seguridad colateral (separado, revisar)

IT-06 (WORKGROUP, cuenta `Admin`) descargó **ngrok** en agosto (Defender lo bloqueó). ngrok abre
túneles de entrada; en equipos con el agente RDP es riesgo de seguridad. Revisar si otras PCs
tienen ngrok u otras herramientas no autorizadas.

## Mejora a implementar

Alerta "sin latido > N min" usando `computadora.ultimo_latido` (umbral `sin-conexion-tras-segundos`,
hoy 90 s) para enterarse en minutos, no a la mañana siguiente.

## Recuperación aplicada

Reinstalación del agente por PC (token regenerado en el portal + `install`), empujado por Splashtop.
Procedimiento en la sección "Runbook de recuperación" (ver conversación / README del agente).
