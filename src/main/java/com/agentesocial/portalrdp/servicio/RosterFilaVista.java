package com.agentesocial.portalrdp.servicio;

/** Estado de un empleado en el roster: si esta fichado y su ultima entrada. */
public record RosterFilaVista(
        Long empleadoId,
        String nombre,
        String departamento,
        boolean fichado,
        String ultimaEntradaTexto) {
}
