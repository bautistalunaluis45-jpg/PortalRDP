package com.agentesocial.portalrdp.servicio;

/** Un empleado con jornada abierta ahora mismo (vista "en vivo" del admin). */
public record EnVivoFilaVista(
        Long empleadoId,
        String nombre,
        String departamento,
        String fechaTexto,
        String horaEntradaTexto) {
}
