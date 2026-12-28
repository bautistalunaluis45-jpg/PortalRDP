package com.agentesocial.portalrdp.servicio;

/**
 * Una fila del historial de movimientos de vacaciones para la vista del empleado.
 * {@code cantidadTexto} ya viene con signo (p. ej. "+1.00 h" / "-4.00 h").
 */
public record MovimientoVacacionesVista(
        Long id,
        String fechaTexto,
        String tipo,
        String cantidadTexto,
        boolean positivo,
        String nota,
        String fechaVacacionTexto,
        boolean anulado,
        boolean anulable) {
}
