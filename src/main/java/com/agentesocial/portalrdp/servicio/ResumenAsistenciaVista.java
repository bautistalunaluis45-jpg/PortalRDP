package com.agentesocial.portalrdp.servicio;

/**
 * KPIs del dia para el panel de administracion de asistencia.
 *
 * @param empleados      total de empleados provisionados
 * @param fichadosAhora  cuantos tienen una jornada abierta ahora mismo
 * @param jornadasHoy    jornadas (no anuladas) con fecha laboral de hoy
 * @param totalHoyTexto  suma de duraciones de las jornadas cerradas de hoy
 */
public record ResumenAsistenciaVista(
        int empleados,
        int fichadosAhora,
        int jornadasHoy,
        String totalHoyTexto) {
}
