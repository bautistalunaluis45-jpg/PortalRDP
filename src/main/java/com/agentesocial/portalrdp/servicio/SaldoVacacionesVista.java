package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Vista del banco de vacaciones del empleado: saldo disponible, progreso hacia el
 * proximo credito y su historial de movimientos.
 */
public record SaldoVacacionesVista(
        String saldoTexto,
        long saldoCentesimas,
        boolean activo,
        boolean acumula,
        String reglaTexto,
        String progresoActualTexto,
        String progresoObjetivoTexto,
        int progresoPct,
        String faltanTexto,
        List<MovimientoVacacionesVista> movimientos) {
}
