package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Historial de horas del empleado para un periodo de dos semanas, agrupado por día.
 *
 * @param periodoTexto      "dd/MM/yyyy – dd/MM/yyyy"
 * @param anteriorIso       fecha dentro del periodo anterior (navegación)
 * @param siguienteIso      fecha dentro del periodo siguiente (navegación)
 * @param totalTexto        total de horas TRABAJADAS del periodo
 * @param vacacionesTexto   total de horas de VACACIONES del periodo (pagadas)
 * @param totalGeneralTexto total general = trabajado + vacaciones
 * @param tieneVacaciones   si hay vacaciones en el periodo (para mostrar el desglose)
 * @param generadoTexto     lo generado (bruto) sobre trabajado + vacaciones, o null si no hay tarifa y está abierto
 * @param periodoCerrado    si el periodo ya se cerró
 * @param dias              días con jornadas y/o vacaciones, más recientes primero
 */
public record TimesheetVista(
        String periodoTexto,
        String anteriorIso,
        String siguienteIso,
        String totalTexto,
        String vacacionesTexto,
        String totalGeneralTexto,
        boolean tieneVacaciones,
        String generadoTexto,
        boolean periodoCerrado,
        List<DiaTimesheetVista> dias) {
}
