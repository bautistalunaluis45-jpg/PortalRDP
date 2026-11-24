package com.agentesocial.portalrdp.servicio;

import java.time.LocalDate;

/** Filtros de la lista de registros de asistencia del admin (todos opcionales). */
public record FiltroRegistros(
        Long empleadoId,
        LocalDate desde,
        LocalDate hasta) {
}
