package com.agentesocial.portalrdp.servicio;

/** Credencial de suscripción a la que un empleado tiene acceso (vista «Mis accesos»). */
public record MisCredencialVista(
        Long id,
        String nombre,
        String proveedor,
        String correo,
        boolean tieneCredencial) {
}
