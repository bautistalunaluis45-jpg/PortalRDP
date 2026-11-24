package com.agentesocial.portalrdp.servicio;

/** Una tarifa del historial de un empleado, formateada. */
public record TarifaVista(
        Long id,
        String tipoTexto,
        String montoTexto,
        String vigenteDesdeTexto) {
}
