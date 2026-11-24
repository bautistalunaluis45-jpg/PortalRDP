package com.agentesocial.portalrdp.dominio;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Cierre de un periodo de nomina. Inmutable una vez creado (un cierre por periodo).
 * El detalle por empleado vive en "cierre_periodo_pago". Tabla "cierre_periodo" (V16).
 */
@Entity
@Table(name = "cierre_periodo")
public class CierrePeriodo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "periodo_inicio", nullable = false, unique = true)
    private LocalDate periodoInicio;

    @Column(name = "periodo_fin", nullable = false)
    private LocalDate periodoFin;

    @Column(name = "total_minutos", nullable = false)
    private int totalMinutos;

    @Column(nullable = false, length = 8)
    private String moneda;

    @Column(name = "cerrado_por_id")
    private Long cerradoPorId;

    @Column(name = "cerrado_en", nullable = false)
    private Instant cerradoEn;

    protected CierrePeriodo() {
        // requerido por JPA
    }

    public CierrePeriodo(LocalDate periodoInicio, LocalDate periodoFin, int totalMinutos,
                         String moneda, Long cerradoPorId) {
        this.periodoInicio = periodoInicio;
        this.periodoFin = periodoFin;
        this.totalMinutos = totalMinutos;
        this.moneda = moneda;
        this.cerradoPorId = cerradoPorId;
    }

    @PrePersist
    void alCrear() {
        this.cerradoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public LocalDate getPeriodoInicio() {
        return periodoInicio;
    }

    public LocalDate getPeriodoFin() {
        return periodoFin;
    }

    public int getTotalMinutos() {
        return totalMinutos;
    }

    public String getMoneda() {
        return moneda;
    }

    public Long getCerradoPorId() {
        return cerradoPorId;
    }

    public Instant getCerradoEn() {
        return cerradoEn;
    }
}
