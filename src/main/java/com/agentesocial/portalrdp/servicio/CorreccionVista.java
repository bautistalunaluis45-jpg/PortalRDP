package com.agentesocial.portalrdp.servicio;

/** Una correccion del historial de una jornada, ya formateada. */
public record CorreccionVista(
        String fechaTexto,
        String anteriorTexto,
        String nuevoTexto,
        String motivo) {
}
