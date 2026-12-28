package com.agentesocial.portalrdp.dominio;

/**
 * Cómo se cobra una suscripción: un monto fijo por ciclo (p. ej. Adobe) o un precio
 * por asiento multiplicado por la cantidad de asientos contratados.
 */
public enum ModeloCostoSuscripcion {

    MONTO_FIJO("Monto fijo"),
    POR_ASIENTO("Por asiento");

    private final String etiqueta;

    ModeloCostoSuscripcion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
