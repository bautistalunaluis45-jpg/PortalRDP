package com.agentesocial.portalrdp.repositorio;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.agentesocial.portalrdp.dominio.RevisionReporte;

public interface RevisionReporteRepository extends JpaRepository<RevisionReporte, Long> {

    /** Versiones de un reporte (mas nuevas primero). */
    List<RevisionReporte> findByReporte_IdOrderByGuardadoEnDesc(Long reporteId);

    /** Conteo de revisiones por reporte, para un conjunto de reportes (evita N+1). */
    @Query("select v.reporte.id, count(v) from RevisionReporte v "
            + "where v.reporte.id in :reporteIds group by v.reporte.id")
    List<Object[]> contarPorReporte(@Param("reporteIds") Collection<Long> reporteIds);
}
