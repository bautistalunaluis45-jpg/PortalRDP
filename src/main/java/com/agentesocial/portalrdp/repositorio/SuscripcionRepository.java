package com.agentesocial.portalrdp.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.Suscripcion;

public interface SuscripcionRepository extends JpaRepository<Suscripcion, Long> {

    /** Todas, activas primero y luego por nombre (listado del catálogo). */
    List<Suscripcion> findAllByOrderByActivaDescNombreAsc();

    /** Solo las activas (para KPIs de gasto recurrente). */
    List<Suscripcion> findByActivaTrue();
}
