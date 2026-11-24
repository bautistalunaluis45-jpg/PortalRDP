package com.agentesocial.portalrdp.servicio;

/**
 * Una jornada vista por el admin, con su estado y numero de correcciones.
 * estado es "ABIERTA", "CERRADA" o "ANULADA".
 */
public record RegistroAdminVista(
        Long id,
        Long empleadoId,
        String empleadoNombre,
        String fechaTexto,
        String entradaTexto,
        String salidaTexto,
        String duracionTexto,
        String estado,
        String origenTexto,
        int numCorrecciones,
        boolean anulado,
        boolean abierto) {
}
