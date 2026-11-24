package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Un día del timesheet: sus jornadas agrupadas y el total de horas del día.
 *
 * @param diaSemana  "Lunes", "Martes", …
 * @param fechaTexto "dd/MM/yyyy"
 * @param totalTexto total de horas del día (suma de sus jornadas)
 * @param punches    jornadas del día, cronológicas
 */
public record DiaTimesheetVista(
        String diaSemana,
        String fechaTexto,
        String totalTexto,
        List<PunchVista> punches) {
}
