package com.agentesocial.portalrdp.servicio;

/** Un reporte diario del empleado (solo lectura, en el historial). Campos en HTML saneado. */
public record ReporteVista(
        String fechaTexto,
        String hiceHtml,
        String hareHtml,
        String actualizadoTexto,
        boolean editado) {
}
