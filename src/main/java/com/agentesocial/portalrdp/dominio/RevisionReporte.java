package com.agentesocial.portalrdp.dominio;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Version guardada de un reporte diario (historial inmutable). Se crea una por
 * cada guardado del reporte. Tabla "revision_reporte" (V14).
 */
@Entity
@Table(name = "revision_reporte")
public class RevisionReporte {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporte_id", nullable = false)
    private ReporteDiario reporte;

    @Column(nullable = false, columnDefinition = "text")
    private String contenido;

    @Column(name = "plan_manana", columnDefinition = "text")
    private String planManana;

    @Column(name = "guardado_en", nullable = false)
    private Instant guardadoEn;

    protected RevisionReporte() {
        // requerido por JPA
    }

    public RevisionReporte(ReporteDiario reporte, String contenido, String planManana) {
        this.reporte = reporte;
        this.contenido = contenido;
        this.planManana = planManana;
    }

    @PrePersist
    void alCrear() {
        this.guardadoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public ReporteDiario getReporte() {
        return reporte;
    }

    public String getContenido() {
        return contenido;
    }

    public String getPlanManana() {
        return planManana;
    }

    public Instant getGuardadoEn() {
        return guardadoEn;
    }
}
