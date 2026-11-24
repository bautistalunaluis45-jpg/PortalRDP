package com.agentesocial.portalrdp.dominio;

/** Tipo de tarifa de un empleado: por hora trabajada o una cantidad fija por periodo. */
public enum TipoTarifa {
    HORA,
    QUINCENA;

    /** Etiqueta legible para la interfaz. */
    public String etiqueta() {
        return switch (this) {
            case HORA -> "Por hora";
            case QUINCENA -> "Quincenal fija";
        };
    }
}
