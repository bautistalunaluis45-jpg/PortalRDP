package com.agentesocial.portalrdp.servicio;

/**
 * Una jornada para mostrar en la interfaz, ya formateada en la zona del empleado.
 * salidaTexto es "—" mientras la jornada siga abierta.
 */
public record RegistroTiempoVista(
        Long id,
        String fechaTexto,
        String entradaTexto,
        String salidaTexto,
        String duracionTexto,
        boolean abierto,
        String origenTexto) {
}
