package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Un día del timesheet: sus jornadas agrupadas y el total de horas del día.
 *
 * @param diaSemana  "Lunes", "Martes", …
 * @param fechaTexto "dd/MM/yyyy"
 * @param totalTexto total de horas TRABAJADAS del día (suma de sus jornadas; no incluye vacaciones)
 * @param punches    jornadas del día, cronológicas
 * @param vacaciones vacaciones tomadas ese día (líneas aparte, no suman a lo trabajado)
 */
public record DiaTimesheetVista(
        String diaSemana,
        String fechaTexto,
        String totalTexto,
        List<PunchVista> punches,
        List<VacacionTimesheetVista> vacaciones) {
}
