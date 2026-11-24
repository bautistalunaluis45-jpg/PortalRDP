package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Detalle de una jornada para la pantalla de edicion del admin: la jornada,
 * su historial de correcciones y los valores locales para prellenar el formulario
 * de correccion ("yyyy-MM-ddTHH:mm", zona del empleado). salidaInput es "" si esta abierta.
 */
public record RegistroDetalleVista(
        RegistroAdminVista registro,
        List<CorreccionVista> correcciones,
        String motivoAnulacion,
        String entradaInput,
        String salidaInput) {
}
