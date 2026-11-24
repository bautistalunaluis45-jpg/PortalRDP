package com.agentesocial.portalrdp.repositorio;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.agentesocial.portalrdp.dominio.RegistroLlegada;

public interface RegistroLlegadaRepository
        extends JpaRepository<RegistroLlegada, Long>, JpaSpecificationExecutor<RegistroLlegada> {

    /** Llegadas recientes del empleado (mas nuevas primero). */
    List<RegistroLlegada> findByEmpleado_IdOrderByLlegadaEnDesc(Long empleadoId, Pageable pageable);
}
