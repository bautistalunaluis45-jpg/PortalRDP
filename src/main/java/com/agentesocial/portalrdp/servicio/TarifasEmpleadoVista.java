package com.agentesocial.portalrdp.servicio;

import java.util.List;

/** Historial de tarifas de un empleado (pantalla de administración). */
public record TarifasEmpleadoVista(
        Long empleadoId,
        String empleadoNombre,
        String moneda,
        List<TarifaVista> tarifas) {
}
