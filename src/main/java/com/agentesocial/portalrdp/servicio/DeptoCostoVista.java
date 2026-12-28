package com.agentesocial.portalrdp.servicio;

/** Fila del ranking de departamentos por costo en un rango. */
public record DeptoCostoVista(
        String nombre,
        String costoTexto,
        int pct,
        String horasTexto,
        int empleados,
        String costoPromedioTexto) {
}
