package com.agentesocial.portalrdp.dominio;

/**
 * Rol del usuario en el portal. Determina que ve y que puede hacer.
 * Ver docs/decisiones.md seccion 3.
 */
public enum Rol {
    EMPLEADO,
    MANAGER,
    MANAGER_DEPTO,
    ADMIN;

    /** Etiqueta legible para la interfaz. */
    public String etiqueta() {
        return switch (this) {
            case EMPLEADO -> "Empleado";
            case MANAGER -> "Manager global";
            case MANAGER_DEPTO -> "Manager de departamento";
            case ADMIN -> "Administrador";
        };
    }

    /** True si es cualquiera de los dos tipos de manager. */
    public boolean esManager() {
        return this == MANAGER || this == MANAGER_DEPTO;
    }
}
