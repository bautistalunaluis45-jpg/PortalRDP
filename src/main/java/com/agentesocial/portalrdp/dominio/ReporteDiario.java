package com.agentesocial.portalrdp.dominio;

import java.time.Instant;
import java.time.LocalDate;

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
 * Reporte diario de un empleado: un resumen de lo trabajado ese dia. Unico por
 * empleado y fecha laboral (se edita, no se duplica). Tabla "reporte_diario" (V14).
 */
@Entity
@Table(name = "reporte_diario")
public class ReporteDiario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empleado_id", nullable = false)
    private Empleado empleado;

    @Column(name = "fecha_laboral", nullable = false)
    private LocalDate fechaLaboral;

    /** "Que hice hoy" (obligatorio). Puntos separados por saltos de linea. */
    @Column(nullable = false, columnDefinition = "text")
    private String contenido;

    /** "Que hare manana" (opcional). Puntos separados por saltos de linea. */
    @Column(name = "plan_manana", columnDefinition = "text")
    private String planManana;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected ReporteDiario() {
        // requerido por JPA
    }

    public ReporteDiario(Empleado empleado, LocalDate fechaLaboral, String contenido, String planManana) {
        this.empleado = empleado;
        this.fechaLaboral = fechaLaboral;
        this.contenido = contenido;
        this.planManana = planManana;
    }

    @PrePersist
    void alCrear() {
        Instant ahora = Instant.now();
        this.creadoEn = ahora;
        this.actualizadoEn = ahora;
    }

    @PreUpdate
    void alActualizar() {
        this.actualizadoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Empleado getEmpleado() {
        return empleado;
    }

    public LocalDate getFechaLaboral() {
        return fechaLaboral;
    }

    public String getContenido() {
        return contenido;
    }

    public void setContenido(String contenido) {
        this.contenido = contenido;
    }

    public String getPlanManana() {
        return planManana;
    }

    public void setPlanManana(String planManana) {
        this.planManana = planManana;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }

    /** True si se editó después de crearse. */
    public boolean fueEditado() {
        return actualizadoEn != null && creadoEn != null && actualizadoEn.isAfter(creadoEn);
    }
}
