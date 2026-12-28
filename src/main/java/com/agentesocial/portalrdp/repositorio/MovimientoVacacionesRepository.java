package com.agentesocial.portalrdp.repositorio;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.agentesocial.portalrdp.dominio.MovimientoVacaciones;
import com.agentesocial.portalrdp.dominio.TipoMovimientoVacaciones;

public interface MovimientoVacacionesRepository extends JpaRepository<MovimientoVacaciones, Long> {

    /** Historial de movimientos del empleado (mas recientes primero). */
    List<MovimientoVacaciones> findByEmpleado_IdOrderByCreadoEnDesc(Long empleadoId);

    /** Canjes vigentes del empleado imputados a dias de un periodo (para el timesheet). */
    List<MovimientoVacaciones> findByEmpleado_IdAndTipoAndAnuladoEnIsNullAndFechaVacacionBetweenOrderByFechaVacacionAsc(
            Long empleadoId, TipoMovimientoVacaciones tipo, LocalDate inicio, LocalDate fin);

    /**
     * Centesimas de vacaciones (canjes vigentes) imputadas a cada empleado en un periodo,
     * ya en POSITIVO: filas {empleadoId, centesimas}. Para sumarlas al pago de la nomina.
     */
    @Query("select m.empleado.id, -coalesce(sum(m.centesimas), 0) from MovimientoVacaciones m "
            + "where m.tipo = com.agentesocial.portalrdp.dominio.TipoMovimientoVacaciones.CANJE "
            + "and m.anuladoEn is null and m.fechaVacacion between :inicio and :fin "
            + "group by m.empleado.id")
    List<Object[]> vacacionCentesimasPorEmpleado(@Param("inicio") LocalDate inicio, @Param("fin") LocalDate fin);

    /** Saldo del empleado: suma de centesimas de movimientos no anulados. */
    @Query("select coalesce(sum(m.centesimas), 0) from MovimientoVacaciones m "
            + "where m.empleado.id = :empleadoId and m.anuladoEn is null")
    long saldoCentesimas(@Param("empleadoId") Long empleadoId);

    /** Saldo (centesimas) por empleado para todos: filas {empleadoId, saldoCentesimas}. Evita N+1. */
    @Query("select m.empleado.id, coalesce(sum(m.centesimas), 0) from MovimientoVacaciones m "
            + "where m.anuladoEn is null group by m.empleado.id")
    List<Object[]> saldoPorEmpleado();
}
