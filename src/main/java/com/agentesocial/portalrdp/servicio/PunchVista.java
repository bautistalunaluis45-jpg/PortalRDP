package com.agentesocial.portalrdp.servicio;

/**
 * Una jornada fichada dentro de un día (fila del timesheet).
 *
 * @param entradaTexto hora de entrada
 * @param salidaTexto  hora de salida, o "—" si sigue abierta
 * @param horasTexto   horas de esa jornada (centésimas), o "—" si está abierta
 * @param abierto      si la jornada sigue abierta
 */
public record PunchVista(
        String entradaTexto,
        String salidaTexto,
        String horasTexto,
        boolean abierto) {
}
