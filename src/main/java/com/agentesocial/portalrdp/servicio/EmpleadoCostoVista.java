package com.agentesocial.portalrdp.servicio;

/**
 * Fila del ranking de empleados por costo en un rango. {@code pct} es el porcentaje
 * del costo total (entero, para el arco del anillo); {@code pctTexto} el mismo valor
 * a dos decimales para mostrar.
 */
public record EmpleadoCostoVista(
        String nombre,
        String departamento,
        String costoTexto,
        int pct,
        String pctTexto,
        String horasTexto,
        String horasPromedioDiaTexto) {
}
