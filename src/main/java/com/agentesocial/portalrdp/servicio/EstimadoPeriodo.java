package com.agentesocial.portalrdp.servicio;

/**
 * Lo generado (bruto) por un empleado en un periodo, para mostrarle en su historial.
 *
 * @param generadoTexto monto formateado (p. ej. "$420.00 USD"), o null si no hay tarifa
 *                      aplicable y el periodo sigue abierto (en ese caso no se muestra dinero)
 * @param cerrado       si el periodo ya se cerró (monto final congelado) o sigue abierto (estimado "hasta ahora")
 */
public record EstimadoPeriodo(String generadoTexto, boolean cerrado) {
}
