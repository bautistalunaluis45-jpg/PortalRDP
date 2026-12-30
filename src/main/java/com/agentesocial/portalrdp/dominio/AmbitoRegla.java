package com.agentesocial.portalrdp.dominio;

/**
 * Ámbito al que aplica una regla de vacaciones (override del esquema global).
 * Precedencia al resolver: USUARIO gana sobre DEPARTAMENTO, y ambos sobre el global.
 */
public enum AmbitoRegla {
    DEPARTAMENTO,
    USUARIO
}
