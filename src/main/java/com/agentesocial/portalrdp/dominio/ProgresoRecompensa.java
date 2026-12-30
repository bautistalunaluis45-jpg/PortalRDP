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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * Contabilidad de acumulacion de recompensas de un empleado: la marca de agua de
 * creditos (horas de vacaciones) ya otorgados por sus horas trabajadas. Permite
 * que recalcular sea idempotente y que la acumulacion solo crezca. Tabla
 * "recompensa_progreso" (V23).
 */
@Entity
@Table(name = "recompensa_progreso")
public class ProgresoRecompensa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empleado_id", nullable = false, unique = true)
    private Empleado empleado;

    @Column(name = "creditos_otorgados", nullable = false)
    private long creditosOtorgados;

    /** Último año cuya asignación fija ya se otorgó (idempotencia del grant anual). */
    @Column(name = "ultimo_anio_asignado")
    private Integer ultimoAnioAsignado;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected ProgresoRecompensa() {
        // requerido por JPA
    }

    public ProgresoRecompensa(Empleado empleado) {
        this.empleado = empleado;
        this.creditosOtorgados = 0;
    }

    @PrePersist
    @PreUpdate
    void sellar() {
        this.actualizadoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Empleado getEmpleado() {
        return empleado;
    }

    public long getCreditosOtorgados() {
        return creditosOtorgados;
    }

    public void setCreditosOtorgados(long creditosOtorgados) {
        this.creditosOtorgados = creditosOtorgados;
    }

    public Integer getUltimoAnioAsignado() {
        return ultimoAnioAsignado;
    }

    public void setUltimoAnioAsignado(Integer ultimoAnioAsignado) {
        this.ultimoAnioAsignado = ultimoAnioAsignado;
    }
}
