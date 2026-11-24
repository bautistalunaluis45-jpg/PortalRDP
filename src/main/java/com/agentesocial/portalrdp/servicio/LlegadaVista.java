package com.agentesocial.portalrdp.servicio;

/** Una llegada del empleado (check-in), formateada para mostrar. */
public record LlegadaVista(
        String fechaHoraTexto,
        String zonaNombre,
        String distanciaTexto,
        String nota,
        String mapsUrl,
        boolean dentro) {
}
