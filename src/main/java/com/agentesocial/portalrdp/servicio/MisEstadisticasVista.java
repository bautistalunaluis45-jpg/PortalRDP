package com.agentesocial.portalrdp.servicio;

import java.util.List;

/**
 * Panel personal del empleado ("Mis estadísticas"): sus horas e ingreso bruto
 * estimado por año fiscal, con drill a trimestre. Incluye el resumen del periodo
 * de nómina en curso y su saldo de vacaciones. Es la versión individual de la
 * analítica de mano de obra: solo ve sus propios datos.
 */
public record MisEstadisticasVista(
        int anio,
        List<Integer> anios,
        int qSeleccionado,   // 0 = todo el año; 1..4 = trimestre
        String rangoTexto,
        int periodos,
        boolean tieneTarifa,
        // Totales del alcance (año o trimestre)
        String horasTotalTexto,
        String ingresoTotalTexto,
        int diasTrabajados,
        String horasPromedioDiaTexto,
        String tarifaEfectivaTexto,
        // Periodo de nómina en curso
        String periodoActualTexto,
        String periodoActualHorasTexto,
        String periodoActualIngresoTexto,
        boolean periodoActualCerrado,
        // Vacaciones
        String saldoVacacionesTexto,
        // Tendencia: los 4 trimestres del año
        List<TrimestreCostoVista> trimestres) {
}
