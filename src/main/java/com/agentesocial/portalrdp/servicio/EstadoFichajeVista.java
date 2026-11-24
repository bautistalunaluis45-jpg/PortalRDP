package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Estado actual de fichaje del empleado para la pantalla de asistencia.
 *
 * <p>La duracion no se muestra mientras la jornada sigue abierta: solo se calcula
 * al fichar la salida. Por eso {@code totalHoyTexto} suma unicamente las jornadas
 * ya cerradas del dia.
 *
 * @param fichado          true si tiene una jornada abierta ahora mismo
 * @param horaEntradaTexto hora de entrada de la jornada abierta (p. ej. "09:03"), o null
 * @param totalHoyTexto    total trabajado hoy, contando solo las jornadas cerradas
 * @param hoy              jornadas de hoy, cronologicas
 */
public record EstadoFichajeVista(
        boolean fichado,
        String horaEntradaTexto,
        String totalHoyTexto,
        List<RegistroTiempoVista> hoy) {
}
