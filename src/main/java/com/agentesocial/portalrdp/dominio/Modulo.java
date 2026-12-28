package com.agentesocial.portalrdp.dominio;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Subsistema del portal al que se concede acceso. Es el registro central de
 * módulos: cada uno declara su etiqueta y los niveles que admite. Agregar un
 * módulo nuevo (una función del portal) es añadir un valor aquí; aparece solo en
 * la pantalla de accesos, el menú y las reglas de seguridad. Ver docs/decisiones.md
 * sección 3.
 */
public enum Modulo {

    /** Administración del portal: usuarios, departamentos y auditoría. Sin nivel empleado. */
    PORTAL("Portal", "Administración del portal: usuarios, departamentos y auditoría.",
            EnumSet.of(NivelAcceso.ADMIN_DEPTO, NivelAcceso.ADMIN_GLOBAL)),

    /** Acceso remoto (RDP): sesiones, conectar, shadow y desconectar. */
    ACCESO_REMOTO("Acceso remoto", "Lanzar sesiones RDP; conectar, shadow y desconectar PCs.",
            EnumSet.allOf(NivelAcceso.class)),

    /**
     * OnTheClock: fichaje, reportes, ubicación y nómina de asistencia. No admite
     * nivel de departamento: la administración no está acotada por departamento
     * (el panel y la nómina son de toda la empresa), así que solo tiene sentido el
     * administrador global. Ver AutorizacionWeb.
     */
    ONTHECLOCK("OnTheClock", "Fichaje, reportes, ubicación y nómina de asistencia.",
            EnumSet.of(NivelAcceso.EMPLEADO, NivelAcceso.ADMIN_GLOBAL)),

    /** Finanzas: costos de la empresa (mano de obra y suscripciones). Solo admin global. */
    FINANZAS("Finanzas", "Costos de la empresa: mano de obra y suscripciones.",
            EnumSet.of(NivelAcceso.ADMIN_GLOBAL)),

    /** Suscripciones y licencias: catálogo, credenciales y acceso. Empleado ve lo que se le concede. */
    SUSCRIPCIONES("Suscripciones", "Licencias de software: catálogo, costos, credenciales y accesos.",
            EnumSet.of(NivelAcceso.EMPLEADO, NivelAcceso.ADMIN_GLOBAL));

    private final String etiqueta;
    private final String descripcion;
    private final Set<NivelAcceso> niveles;

    Modulo(String etiqueta, String descripcion, Set<NivelAcceso> niveles) {
        this.etiqueta = etiqueta;
        this.descripcion = descripcion;
        this.niveles = niveles;
    }

    public String etiqueta() {
        return etiqueta;
    }

    public String descripcion() {
        return descripcion;
    }

    /** Niveles que admite este módulo, en orden natural (empleado → admin global). */
    public List<NivelAcceso> niveles() {
        return NivelAcceso.values() == null ? List.of()
                : java.util.Arrays.stream(NivelAcceso.values()).filter(niveles::contains).toList();
    }

    public boolean admite(NivelAcceso nivel) {
        return niveles.contains(nivel);
    }

    /** Cadena de autoridad de Spring Security para este par módulo/nivel, p. ej. "ONTHECLOCK:ADMIN_DEPTO". */
    public String autoridad(NivelAcceso nivel) {
        return name() + ":" + nivel.name();
    }

    /** Igual que {@link #autoridad(NivelAcceso)} pero estático, para reglas de seguridad. */
    public static String autoridad(Modulo modulo, NivelAcceso nivel) {
        return modulo.name() + ":" + nivel.name();
    }
}
