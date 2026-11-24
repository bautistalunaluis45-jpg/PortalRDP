package com.agentesocial.portalrdp.repositorio;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.agentesocial.portalrdp.dominio.ReporteDiario;

public interface ReporteDiarioRepository
        extends JpaRepository<ReporteDiario, Long>, JpaSpecificationExecutor<ReporteDiario> {

    /** Reporte de un empleado para una fecha concreta, si existe. */
    Optional<ReporteDiario> findByEmpleado_IdAndFechaLaboral(Long empleadoId, LocalDate fechaLaboral);

    /** Reportes del empleado, mas recientes primero. */
    List<ReporteDiario> findByEmpleado_IdOrderByFechaLaboralDesc(Long empleadoId);

    /** Fechas con reporte del empleado desde una fecha (para calcular pendientes). */
    @Query("select r.fechaLaboral from ReporteDiario r "
            + "where r.empleado.id = :empleadoId and r.fechaLaboral >= :desde")
    List<LocalDate> fechasConReporte(@Param("empleadoId") Long empleadoId, @Param("desde") LocalDate desde);
}
