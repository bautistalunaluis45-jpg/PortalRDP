package com.agentesocial.portalrdp.repositorio;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.VerificacionNomina;

public interface VerificacionNominaRepository extends JpaRepository<VerificacionNomina, Long> {

    Optional<VerificacionNomina> findByEmpleadoIdAndPeriodoInicio(Long empleadoId, LocalDate periodoInicio);

    List<VerificacionNomina> findByPeriodoInicio(LocalDate periodoInicio);
}
