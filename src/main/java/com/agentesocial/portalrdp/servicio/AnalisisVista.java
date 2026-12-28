package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Panel de analítica de OnTheClock por año fiscal, con drill a trimestre (Q1–Q4).
 * KPIs, ranking de departamentos y de empleados por costo, y tendencia trimestral.
 */
public record AnalisisVista(
        int anio,
        List<Integer> anios,
        int qSeleccionado,   // 0 = todo el año; 1..4 = trimestre
        String rangoTexto,
        int periodos,
        String costoTotalTexto,
        String horasTotalTexto,
        String fteTexto,
        String burnRateTexto,
        String costoPromedioTexto,
        String horasPromedioTexto,
        String costoPorHoraTexto,
        List<DeptoCostoVista> departamentos,
        List<EmpleadoCostoVista> topEmpleados,
        List<TrimestreCostoVista> trimestres) {
}
