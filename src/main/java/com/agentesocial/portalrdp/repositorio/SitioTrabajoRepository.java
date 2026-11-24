package com.agentesocial.portalrdp.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.SitioTrabajo;

public interface SitioTrabajoRepository extends JpaRepository<SitioTrabajo, Long> {

    /** Zonas activas, para evaluar en qué zona cae una llegada. */
    List<SitioTrabajo> findByActivoTrueOrderByNombreAsc();

    /** Todas las zonas (admin), ordenadas por nombre. */
    List<SitioTrabajo> findAllByOrderByNombreAsc();
}
