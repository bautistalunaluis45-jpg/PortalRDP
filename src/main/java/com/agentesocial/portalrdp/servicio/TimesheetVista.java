package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Historial de horas del empleado para un periodo de dos semanas, agrupado por día.
 *
 * @param periodoTexto   "dd/MM/yyyy – dd/MM/yyyy"
 * @param anteriorIso    fecha dentro del periodo anterior (navegación)
 * @param siguienteIso   fecha dentro del periodo siguiente (navegación)
 * @param totalTexto     total de horas del periodo (suma de los días)
 * @param generadoTexto  lo generado (bruto) según su tarifa, o null si no hay tarifa y está abierto
 * @param periodoCerrado si el periodo ya se cerró
 * @param dias           días con jornadas, más recientes primero
 */
public record TimesheetVista(
        String periodoTexto,
        String anteriorIso,
        String siguienteIso,
        String totalTexto,
        String generadoTexto,
        boolean periodoCerrado,
        List<DiaTimesheetVista> dias) {
}
