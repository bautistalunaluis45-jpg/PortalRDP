package com.agentesocial.portalrdp.dominio;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * Regla de vacaciones que sobrescribe el esquema global para un departamento o un
 * usuario concreto. Si {@code esquema} es ACUMULACION usa {@code centesimasPorCredito};
 * si es ASIGNACION_FIJA usa {@code diasPorAnio}. Tabla "regla_vacaciones" (V27).
 */
@Entity
@Table(name = "regla_vacaciones")
public class ReglaVacaciones {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AmbitoRegla ambito;

    @Column(name = "referencia_id", nullable = false)
    private Long referenciaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EsquemaVacaciones esquema;

    @Column(name = "centesimas_por_credito")
    private Integer centesimasPorCredito;

    @Column(name = "dias_por_anio")
    private Integer diasPorAnio;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    @Column(name = "actualizado_por_id")
    private Long actualizadoPorId;

    protected ReglaVacaciones() {
        // requerido por JPA
    }

    public ReglaVacaciones(AmbitoRegla ambito, Long referenciaId) {
        this.ambito = ambito;
        this.referenciaId = referenciaId;
    }

    /** Fija el esquema de acumulación por horas (N horas trabajadas → 1 h de vacaciones). */
    public void comoAcumulacion(int centesimasPorCredito, Long actorId) {
        this.esquema = EsquemaVacaciones.ACUMULACION;
        this.centesimasPorCredito = centesimasPorCredito;
        this.diasPorAnio = null;
        this.actualizadoPorId = actorId;
    }

    /** Fija el esquema de asignación fija anual (N días al año). */
    public void comoAsignacionFija(int diasPorAnio, Long actorId) {
        this.esquema = EsquemaVacaciones.ASIGNACION_FIJA;
        this.diasPorAnio = diasPorAnio;
        this.centesimasPorCredito = null;
        this.actualizadoPorId = actorId;
    }

    @PrePersist
    @PreUpdate
    void sellar() {
        this.actualizadoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public AmbitoRegla getAmbito() {
        return ambito;
    }

    public Long getReferenciaId() {
        return referenciaId;
    }

    public EsquemaVacaciones getEsquema() {
        return esquema;
    }

    public Integer getCentesimasPorCredito() {
        return centesimasPorCredito;
    }

    public Integer getDiasPorAnio() {
        return diasPorAnio;
    }
}
