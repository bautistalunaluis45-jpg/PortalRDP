package com.agentesocial.portalrdp.servicio;

/** Una llegada vista por el admin (con empleado, ubicacion y estado). */
public record LlegadaAdminVista(
        Long id,
        String empleadoNombre,
        String fechaHoraTexto,
        String zonaNombre,
        String distanciaTexto,
        String nota,
        String mapsUrl,
        boolean dentro,
        boolean anulado) {
}
