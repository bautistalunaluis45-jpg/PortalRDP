package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Pantalla de gestión de asistencia de UN empleado: su estado actual, el periodo
 * en curso (navegable) con el total de horas, y sus jornadas agrupadas por día.
 * Es el segundo nivel del flujo (hub de personas → empleado → jornada).
 */
public record EmpleadoAsistenciaVista(
        Long empleadoId,
        String nombre,
        String departamento,
        boolean fichado,
        String desdeTexto,
        String periodoTexto,
        String anteriorIso,
        String siguienteIso,
        String inicioIso,
        String totalHorasTexto,
        List<DiaAsistenciaAdminVista> dias) {

    /** Un día del periodo con su subtotal y las jornadas de ese día. */
    public record DiaAsistenciaAdminVista(
            String diaSemana,
            String fechaTexto,
            String totalTexto,
            List<RegistroAdminVista> jornadas) {
    }
}
