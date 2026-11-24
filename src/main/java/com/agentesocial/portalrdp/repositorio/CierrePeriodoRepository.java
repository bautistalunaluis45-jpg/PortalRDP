package com.agentesocial.portalrdp.repositorio;

import java.time.LocalDate;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.CierrePeriodo;

public interface CierrePeriodoRepository extends JpaRepository<CierrePeriodo, Long> {

    /** Cierre del periodo que empieza en esa fecha, si ya se cerró. */
    Optional<CierrePeriodo> findByPeriodoInicio(LocalDate periodoInicio);
}
