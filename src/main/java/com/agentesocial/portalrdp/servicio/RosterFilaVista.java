package com.agentesocial.portalrdp.servicio;

/**
 * Una persona en el hub de asistencia del equipo: su estado actual (si está
 * fichada y desde qué hora) y las horas que lleva hoy. Es la fila del listado
 * que sirve de punto de entrada a la gestión por empleado.
 */
public record RosterFilaVista(
        Long empleadoId,
        String nombre,
        String departamento,
        boolean fichado,
        String desdeTexto,
        String horasHoyTexto,
        String ultimaEntradaTexto) {
}
