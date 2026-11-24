-- IP de Tailscale fija asignada a un usuario. Permite atribuir una sesión RDP entrante a un
-- empleado SIN necesidad de lanzar desde el portal: el agente ya reporta la IP de origen del
-- cliente RDP (WTSClientAddress), que sobre el tailnet es la 100.x estable del dispositivo del
-- empleado. El back casa esa IP contra esta columna como fallback de atribución (docs 8).
-- Única (parcial, solo cuando no es nula): dos usuarios no pueden compartir la misma IP, pero
-- muchos usuarios sin IP asignada conviven sin colisionar.
ALTER TABLE usuario ADD COLUMN ip_tailscale varchar(64);

CREATE UNIQUE INDEX ux_usuario_ip_tailscale ON usuario (ip_tailscale) WHERE ip_tailscale IS NOT NULL;
