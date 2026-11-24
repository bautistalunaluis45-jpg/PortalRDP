package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Nómina de un periodo.
 *
 * @param periodoTexto     "dd/MM/yyyy – dd/MM/yyyy"
 * @param inicioIso        inicio del periodo (ISO) para enlaces
 * @param anteriorIso      fecha dentro del periodo anterior (navegación)
 * @param siguienteIso     fecha dentro del periodo siguiente (navegación)
 * @param cerrado          si el periodo ya se cerró (importes congelados)
 * @param cerradoEnTexto   cuándo se cerró, o null
 * @param puedeCerrar      si se puede cerrar ahora (periodo terminado, sin jornadas abiertas, no cerrado)
 * @param jornadasAbiertas jornadas abiertas en el periodo (impiden cerrar)
 * @param totalHorasTexto  total de horas del periodo
 * @param totalPagoTexto   total a pagar
 * @param moneda           moneda
 * @param filas            una fila por empleado
 */
public record NominaVista(
        String periodoTexto,
        String inicioIso,
        String anteriorIso,
        String siguienteIso,
        boolean cerrado,
        String cerradoEnTexto,
        boolean puedeCerrar,
        long jornadasAbiertas,
        String totalHorasTexto,
        String totalPagoTexto,
        String moneda,
        List<FilaNominaVista> filas) {
}
