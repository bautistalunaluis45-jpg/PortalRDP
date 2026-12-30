package com.agentesocial.portalrdp.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.AmbitoRegla;
import com.agentesocial.portalrdp.dominio.ReglaVacaciones;

public interface ReglaVacacionesRepository extends JpaRepository<ReglaVacaciones, Long> {

    Optional<ReglaVacaciones> findByAmbitoAndReferenciaId(AmbitoRegla ambito, Long referenciaId);

    List<ReglaVacaciones> findByAmbito(AmbitoRegla ambito);
}
