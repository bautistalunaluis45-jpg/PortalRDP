package com.agentesocial.portalrdp.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.CierrePeriodoPago;

public interface CierrePeriodoPagoRepository extends JpaRepository<CierrePeriodoPago, Long> {

    /** Pagos congelados de un cierre. */
    List<CierrePeriodoPago> findByCierre_Id(Long cierreId);

    /** Pago congelado de un empleado en un cierre concreto. */
    Optional<CierrePeriodoPago> findByCierre_IdAndEmpleado_Id(Long cierreId, Long empleadoId);
}
