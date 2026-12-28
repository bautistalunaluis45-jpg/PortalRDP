package com.agentesocial.portalrdp.seguridad;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.agentesocial.portalrdp.dominio.Modulo;
import com.agentesocial.portalrdp.dominio.NivelAcceso;

/**
 * Datos del usuario autenticado que usa la capa web, sin importar como inicio
 * sesion (Google en produccion, login simulado en dev). Las dos variantes de
 * principal implementan esta interfaz para que los controladores sean uniformes.
 *
 * <p>La autorización se basa en concesiones por módulo y nivel ("MODULO:NIVEL"),
 * no en un rol único. Ver docs/decisiones.md sección 3.
 */
public interface PrincipalPortal {

    Long getUsuarioId();

    String getNombre();

    String getCorreo();

    /** Autoridades "MODULO:NIVEL" concedidas al usuario (p. ej. "ONTHECLOCK:ADMIN_DEPTO"). */
    Set<String> getAutoridadesModulo();

    default boolean tieneAcceso(Modulo modulo, NivelAcceso nivel) {
        return getAutoridadesModulo().contains(modulo.autoridad(nivel));
    }

    /** ¿Tiene algún nivel (empleado o admin) sobre el módulo? */
    default boolean tieneModulo(Modulo modulo) {
        String prefijo = modulo.name() + ":";
        return getAutoridadesModulo().stream().anyMatch(a -> a.startsWith(prefijo));
    }

    /** ¿Administra el módulo, a nivel departamento o global? */
    default boolean esAdminDe(Modulo modulo) {
        return tieneAcceso(modulo, NivelAcceso.ADMIN_DEPTO) || tieneAcceso(modulo, NivelAcceso.ADMIN_GLOBAL);
    }

    /** ¿Administra el módulo SOLO a nivel departamento (acotado a su depto, sin alcance global)? */
    default boolean soloDeptoEn(Modulo modulo) {
        return tieneAcceso(modulo, NivelAcceso.ADMIN_DEPTO) && !tieneAcceso(modulo, NivelAcceso.ADMIN_GLOBAL);
    }

    // --- Atajos sin argumentos para las plantillas (evitan usar enums/T() en Thymeleaf) ---

    default boolean puedeOnTheClockEmpleado() {
        return tieneAcceso(Modulo.ONTHECLOCK, NivelAcceso.EMPLEADO);
    }

    default boolean puedeOnTheClockAdmin() {
        return esAdminDe(Modulo.ONTHECLOCK);
    }

    /** ¿Puede ver el módulo Finanzas? (admin global de Finanzas o admin del portal). */
    default boolean puedeFinanzas() {
        return tieneAcceso(Modulo.FINANZAS, NivelAcceso.ADMIN_GLOBAL) || puedePortalAdmin();
    }

    /** ¿Administra Suscripciones? (admin global de Suscripciones o admin del portal). */
    default boolean puedeSuscripcionesAdmin() {
        return tieneAcceso(Modulo.SUSCRIPCIONES, NivelAcceso.ADMIN_GLOBAL) || puedePortalAdmin();
    }

    /** ¿Tiene el nivel empleado de Suscripciones (ver las credenciales que le conceden)? */
    default boolean puedeSuscripcionesEmpleado() {
        return tieneAcceso(Modulo.SUSCRIPCIONES, NivelAcceso.EMPLEADO);
    }

    /** ¿Ve algo del módulo Suscripciones (menú)? */
    default boolean puedeSuscripciones() {
        return puedeSuscripcionesAdmin() || puedeSuscripcionesEmpleado();
    }

    default boolean puedeAccesoRemotoEmpleado() {
        return tieneAcceso(Modulo.ACCESO_REMOTO, NivelAcceso.EMPLEADO);
    }

    default boolean puedeAccesoRemotoAdmin() {
        return esAdminDe(Modulo.ACCESO_REMOTO);
    }

    default boolean puedeAccesoRemotoGlobal() {
        return tieneAcceso(Modulo.ACCESO_REMOTO, NivelAcceso.ADMIN_GLOBAL);
    }

    default boolean puedePortalAdmin() {
        return esAdminDe(Modulo.PORTAL);
    }

    /** Convierte las cadenas "MODULO:NIVEL" en autoridades de Spring Security. */
    static Collection<GrantedAuthority> comoAutoridades(Set<String> autoridadesModulo) {
        return autoridadesModulo.stream()
                .map(a -> (GrantedAuthority) new SimpleGrantedAuthority(a))
                .collect(Collectors.toSet());
    }
}
