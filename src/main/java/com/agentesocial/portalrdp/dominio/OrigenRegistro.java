package com.agentesocial.portalrdp.dominio;

/**
 * Quien origino un registro de tiempo. EMPLEADO: el propio empleado ficho.
 * ADMIN: lo registro un administrador en su nombre (fase B).
 */
public enum OrigenRegistro {
    EMPLEADO,
    ADMIN;

    /** Etiqueta legible para la interfaz. */
    public String etiqueta() {
        return switch (this) {
            case EMPLEADO -> "Empleado";
            case ADMIN -> "Administrador";
        };
    }
}
