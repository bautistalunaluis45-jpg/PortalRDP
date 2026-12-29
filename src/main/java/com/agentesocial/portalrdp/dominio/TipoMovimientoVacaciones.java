package com.agentesocial.portalrdp.dominio;

/**
 * Tipo de un movimiento del libro mayor de vacaciones. ACUMULACION (recompensa
 * ganada por horas trabajadas) y AJUSTE (correccion de un admin) suman al saldo;
 * CANJE (el empleado toma vacaciones) lo resta.
 */
public enum TipoMovimientoVacaciones {

    ACUMULACION("Horas ganadas"),
    CANJE("Vacaciones tomadas"),
    AJUSTE("Ajuste");

    private final String etiqueta;

    TipoMovimientoVacaciones(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
