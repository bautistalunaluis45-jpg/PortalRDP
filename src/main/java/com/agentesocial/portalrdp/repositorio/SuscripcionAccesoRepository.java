package com.agentesocial.portalrdp.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.SuscripcionAcceso;

public interface SuscripcionAccesoRepository extends JpaRepository<SuscripcionAcceso, Long> {

    /** Concesiones de una suscripción (quién puede ver sus credenciales). */
    List<SuscripcionAcceso> findBySuscripcion_Id(Long suscripcionId);

    /** Suscripciones a cuyas credenciales tiene acceso un usuario. */
    List<SuscripcionAcceso> findByUsuarioId(Long usuarioId);

    boolean existsBySuscripcion_IdAndUsuarioId(Long suscripcionId, Long usuarioId);

    void deleteBySuscripcion_Id(Long suscripcionId);
}
