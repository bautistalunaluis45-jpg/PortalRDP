package com.agentesocial.portalrdp.servicio;

/** Una versión guardada de un reporte, para el historial del admin (ambos campos en HTML). */
public record RevisionVista(String fechaTexto, String hiceHtml, String hareHtml) {
}
