package com.agentesocial.portalrdp.servicio;

/**
 * Configuracion de recompensas para el formulario de administracion.
 * {@code horasPorCredito} es el valor decimal de horas trabajadas que valen
 * 1 hora de vacaciones (p. ej. "40").
 */
public record RecompensaConfigVista(String horasPorCredito, boolean activo) {
}
