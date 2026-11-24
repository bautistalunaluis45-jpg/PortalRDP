package com.agentesocial.portalrdp.repositorio;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.TarifaEmpleado;

public interface TarifaEmpleadoRepository extends JpaRepository<TarifaEmpleado, Long> {

    /** Historial de tarifas del empleado (más reciente primero). */
    List<TarifaEmpleado> findByEmpleado_IdOrderByVigenteDesdeDesc(Long empleadoId);

    /** Tarifa aplicable a una fecha: la de mayor vigente_desde que no la supere. */
    Optional<TarifaEmpleado> findTopByEmpleado_IdAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(
            Long empleadoId, LocalDate fecha);
}
