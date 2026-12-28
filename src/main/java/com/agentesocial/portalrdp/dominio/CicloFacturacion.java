package com.agentesocial.portalrdp.dominio;

/** Ciclo de facturación de una suscripción. {@code meses} normaliza a mensual. */
public enum CicloFacturacion {

    MENSUAL("Mensual", 1),
    TRIMESTRAL("Trimestral", 3),
    ANUAL("Anual", 12);

    private final String etiqueta;
    private final int meses;

    CicloFacturacion(String etiqueta, int meses) {
        this.etiqueta = etiqueta;
        this.meses = meses;
    }

    public String etiqueta() {
        return etiqueta;
    }

    /** Meses que cubre un pago de este ciclo. */
    public int meses() {
        return meses;
    }
}
