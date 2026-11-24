package com.agentesocial.portalrdp.servicio;

import java.util.List;

/** Detalle de un reporte para el admin: cabecera, ambos campos (HTML) e historial de versiones. */
public record ReporteDetalleAdminVista(
        ReporteAdminVista cabecera,
        String hiceHtml,
        String hareHtml,
        List<RevisionVista> revisiones) {
}
