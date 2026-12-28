package com.agentesocial.portalrdp.servicio;

import java.util.List;

/** Una suscripción en el catálogo (fila de la pantalla de suscripciones). */
public record SuscripcionVista(
        Long id,
        String nombre,
        String proveedor,
        String categoria,
        String modeloTexto,
        String cicloTexto,
        String costoMensualTexto,
        String costoAnualTexto,
        boolean porAsiento,
        int asientosComprados,
        int asientosUsados,
        int asientosLibres,
        int utilizacionPct,
        String desperdicioMensualTexto,
        boolean tieneDesperdicio,
        String renovacionTexto,
        Integer diasRenovacion,
        boolean activa,
        boolean renovacionAutomatica,
        boolean vencida,
        String correo,
        boolean tieneCredencial,
        String granteesTexto,
        String nota,
        // Valores crudos para el formulario de edición:
        String modeloValor,
        String cicloValor,
        String montoValor,
        String precioAsientoValor,
        String fechaInicioIso,
        String fechaRenovacionIso,
        List<Long> grantIds) {
}
