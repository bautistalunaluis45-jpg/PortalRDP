package com.agentesocial.portalrdp.repositorio;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.ProgresoRecompensa;

public interface ProgresoRecompensaRepository extends JpaRepository<ProgresoRecompensa, Long> {

    /** Contabilidad de acumulacion del empleado (si ya existe). */
    Optional<ProgresoRecompensa> findByEmpleado_Id(Long empleadoId);
}
