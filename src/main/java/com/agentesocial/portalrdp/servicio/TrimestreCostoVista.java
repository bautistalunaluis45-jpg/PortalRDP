package com.agentesocial.portalrdp.servicio;

/** Barra de la tendencia trimestral ("cuartos") de un año: costo por trimestre. */
public record TrimestreCostoVista(
        int q,
        String etiqueta,
        String costoTexto,
        String horasTexto,
        int pct) {
}
