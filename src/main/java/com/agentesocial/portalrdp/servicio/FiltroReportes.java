package com.agentesocial.portalrdp.servicio;

import java.time.LocalDate;

/**
 * Filtro de la pantalla de reportes del equipo. El selector principal es un día
 * único ({@code dia}); si {@code dia} es nulo se usa el rango {@code desde..hasta}
 * (modo "periodo"). {@code departamentoId} nulo = todos los departamentos.
 */
public record FiltroReportes(LocalDate dia, LocalDate desde, LocalDate hasta, Long departamentoId) {
}
