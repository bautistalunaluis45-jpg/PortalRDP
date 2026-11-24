package com.agentesocial.portalrdp.servicio;

/** Un reporte diario visto por el admin (fila de la lista). resumen es el contenido recortado. */
public record ReporteAdminVista(
        Long id,
        String empleadoNombre,
        String fechaTexto,
        String resumen,
        String actualizadoTexto,
        int numRevisiones) {
}
