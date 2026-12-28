package com.agentesocial.portalrdp.servicio;

/**
 * Una línea de vacaciones tomadas dentro de un día del timesheet. Se muestra aparte
 * y NO suma a las horas trabajadas del día (no afecta nómina ni acumulación).
 *
 * @param cantidadTexto horas de vacaciones de ese canje, p. ej. "4.00 h"
 * @param nota          nota opcional del canje, o null
 */
public record VacacionTimesheetVista(String cantidadTexto, String nota) {
}
