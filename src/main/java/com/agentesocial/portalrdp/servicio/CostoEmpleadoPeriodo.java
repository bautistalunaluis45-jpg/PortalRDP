package com.agentesocial.portalrdp.servicio;

/**
 * Costo y horas de un empleado en un periodo de nómina (horas trabajadas +
 * vacaciones pagadas). Base para la analítica agregada por rango.
 *
 * @param empleadoId    id del empleado
 * @param centesimas    horas del periodo en centésimas (trabajado + vacaciones)
 * @param pagoCentavos  costo del periodo en centavos, según su tarifa vigente
 */
public record CostoEmpleadoPeriodo(Long empleadoId, long centesimas, long pagoCentavos) {
}
