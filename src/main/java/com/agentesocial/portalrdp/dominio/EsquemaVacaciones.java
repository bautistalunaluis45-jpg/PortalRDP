package com.agentesocial.portalrdp.dominio;

/**
 * Esquema de vacaciones de una persona: cómo se calcula su saldo.
 * ACUMULACION = gana 1 h de vacaciones por cada N horas trabajadas.
 * ASIGNACION_FIJA = recibe N días al año (1 día = 8 h), renovación anual.
 */
public enum EsquemaVacaciones {
    ACUMULACION("Acumulación por horas"),
    ASIGNACION_FIJA("Asignación fija anual");

    private final String etiqueta;

    EsquemaVacaciones(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
