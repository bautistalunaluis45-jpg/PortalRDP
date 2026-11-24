package com.agentesocial.portalrdp.servicio;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Un periodo de nómina: su índice y sus fechas de inicio y fin (inclusive). */
public record PeriodoNomina(int indice, LocalDate inicio, LocalDate fin) {

    /**
     * Periodo (de {@code dias} días, alineado a {@code inicio0}) que contiene a {@code fecha}.
     * Usa floorDiv para que funcione también con fechas anteriores a {@code inicio0}.
     */
    public static PeriodoNomina de(LocalDate fecha, LocalDate inicio0, int dias) {
        long delta = ChronoUnit.DAYS.between(inicio0, fecha);
        long idx = Math.floorDiv(delta, dias);
        LocalDate inicio = inicio0.plusDays(idx * dias);
        return new PeriodoNomina((int) idx, inicio, inicio.plusDays(dias - 1L));
    }
}
