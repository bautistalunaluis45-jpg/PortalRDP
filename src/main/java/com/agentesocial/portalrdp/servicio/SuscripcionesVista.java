package com.agentesocial.portalrdp.servicio;

import java.util.List;

/** Pantalla de suscripciones: KPIs de gasto recurrente + catálogo + renovaciones. */
public record SuscripcionesVista(
        String gastoMensualTexto,
        String gastoAnualTexto,
        String gastoComprometidoTexto,
        int activas,
        int asientosComprados,
        int asientosUsados,
        int utilizacionMediaPct,
        String desperdicioMensualTexto,
        String desperdicioAnualTexto,
        List<RenovacionVista> proximasRenovaciones,
        List<SuscripcionVista> suscripciones,
        List<UsuarioOpcionVista> usuarios) {
}
