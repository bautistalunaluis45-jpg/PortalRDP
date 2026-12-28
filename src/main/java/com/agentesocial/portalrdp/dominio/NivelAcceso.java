package com.agentesocial.portalrdp.dominio;

/**
 * Nivel de acceso de un usuario sobre un módulo. Los niveles son independientes
 * entre sí: tener un nivel de administración NO implica el de empleado. Ver
 * docs/decisiones.md sección 3.
 */
public enum NivelAcceso {
    EMPLEADO,
    ADMIN_DEPTO,
    ADMIN_GLOBAL;

    /** Etiqueta legible para la interfaz. */
    public String etiqueta() {
        return switch (this) {
            case EMPLEADO -> "Empleado";
            case ADMIN_DEPTO -> "Admin de departamento";
            case ADMIN_GLOBAL -> "Admin global";
        };
    }

    public boolean esAdmin() {
        return this == ADMIN_DEPTO || this == ADMIN_GLOBAL;
    }
}
