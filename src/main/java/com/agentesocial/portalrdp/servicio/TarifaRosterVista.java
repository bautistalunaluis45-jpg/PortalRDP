package com.agentesocial.portalrdp.servicio;

/**
 * Fila del listado de empleados para gestionar tarifas: su tarifa vigente actual
 * (o aviso de que no tiene). Es el acceso directo desde el menú a la pantalla de
 * tarifas de cada empleado.
 */
public record TarifaRosterVista(
        Long empleadoId,
        String nombre,
        String departamento,
        String tarifaActualTexto,
        boolean sinTarifa) {
}
