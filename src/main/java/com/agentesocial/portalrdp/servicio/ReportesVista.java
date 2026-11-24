package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Pantalla de reportes del empleado. Solo se puede escribir el reporte de HOY.
 * Los campos son HTML saneado (editor enriquecido).
 *
 * @param fechaHoyTexto fecha de hoy formateada (encabezado del editor)
 * @param hoyHiceHtml   "qué hice hoy" ya guardado (para prellenar el editor), o ""
 * @param hoyHareHtml   "qué haré mañana" ya guardado (para prellenar el editor), o ""
 * @param historial     reportes de días anteriores (solo lectura), más nuevos primero
 */
public record ReportesVista(
        String fechaHoyTexto,
        String hoyHiceHtml,
        String hoyHareHtml,
        List<ReporteVista> historial) {
}
