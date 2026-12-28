package com.agentesocial.portalrdp.servicio;

/** Saldo de vacaciones de un empleado para el panel de administracion. */
public record SaldoEmpleadoVista(
        Long empleadoId,
        String nombre,
        String departamento,
        String saldoTexto,
        long saldoCentesimas) {
}
