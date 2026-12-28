package com.agentesocial.portalrdp.servicio;

/**
 * Resumen del módulo Finanzas: el gasto de la empresa uniendo mano de obra y
 * suscripciones, en base anualizada y mensual.
 */
public record ResumenFinanzasVista(
        int anio,
        String totalAnualTexto,
        String laborAnioTexto,
        String laborAnualizadoTexto,
        String suscripcionesMensualTexto,
        String suscripcionesAnualTexto,
        int laborPct,
        int softwarePct,
        String desperdicioMensualTexto,
        int suscripcionesActivas) {
}
