package com.agentesocial.portalrdp.servicio;

/** Una zona de trabajo para la interfaz de administracion. */
public record SitioVista(
        Long id,
        String nombre,
        double latitud,
        double longitud,
        int radioM,
        boolean activo) {
}
