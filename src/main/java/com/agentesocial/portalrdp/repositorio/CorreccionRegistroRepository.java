package com.agentesocial.portalrdp.repositorio;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.agentesocial.portalrdp.dominio.CorreccionRegistro;

public interface CorreccionRegistroRepository extends JpaRepository<CorreccionRegistro, Long> {

    /** Historial de correcciones de una jornada (mas nuevas primero). */
    List<CorreccionRegistro> findByRegistro_IdOrderByCreadoEnDesc(Long registroId);

    /** Conteo de correcciones por jornada, para un conjunto de jornadas (evita N+1). */
    @Query("select c.registro.id, count(c) from CorreccionRegistro c "
            + "where c.registro.id in :registroIds group by c.registro.id")
    List<Object[]> contarPorRegistro(@Param("registroIds") Collection<Long> registroIds);
}
