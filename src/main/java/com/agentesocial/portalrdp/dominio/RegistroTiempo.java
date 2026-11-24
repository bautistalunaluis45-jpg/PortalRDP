package com.agentesocial.portalrdp.dominio;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * Una jornada fichada: entrada y (luego) salida. La jornada "abierta" tiene
 * salida_en nulo. fecha_laboral agrupa por dia local segun la zona del empleado.
 * Tabla "registro_tiempo" (V12).
 */
@Entity
@Table(name = "registro_tiempo")
public class RegistroTiempo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empleado_id", nullable = false)
    private Empleado empleado;

    @Column(name = "entrada_en", nullable = false)
    private Instant entradaEn;

    @Column(name = "salida_en")
    private Instant salidaEn;

    @Column(name = "fecha_laboral", nullable = false)
    private LocalDate fechaLaboral;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrigenRegistro origen;

    @Column(name = "anulado_en")
    private Instant anuladoEn;

    @Column(name = "anulado_por_id")
    private Long anuladoPorId;

    @Column(name = "motivo_anulacion", length = 300)
    private String motivoAnulacion;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected RegistroTiempo() {
        // requerido por JPA
    }

    public RegistroTiempo(Empleado empleado, Instant entradaEn, LocalDate fechaLaboral, OrigenRegistro origen) {
        this.empleado = empleado;
        this.entradaEn = entradaEn;
        this.fechaLaboral = fechaLaboral;
        this.origen = origen;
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

    public Instant getEntradaEn() {
        return entradaEn;
    }

    public Instant getSalidaEn() {
        return salidaEn;
    }

    public void setSalidaEn(Instant salidaEn) {
        this.salidaEn = salidaEn;
    }

    public LocalDate getFechaLaboral() {
        return fechaLaboral;
    }

    public OrigenRegistro getOrigen() {
        return origen;
    }

    public Instant getAnuladoEn() {
        return anuladoEn;
    }

    public Long getAnuladoPorId() {
        return anuladoPorId;
    }

    public String getMotivoAnulacion() {
        return motivoAnulacion;
    }

    /** True mientras no se haya fichado la salida (y no este anulada). */
    public boolean estaAbierto() {
        return salidaEn == null && anuladoEn == null;
    }

    public boolean estaAnulado() {
        return anuladoEn != null;
    }

    /** Ajusta entrada, salida y fecha laboral (correccion por un admin). salidaNueva puede ser nula. */
    public void corregir(Instant entradaNueva, Instant salidaNueva, LocalDate fechaLaboralNueva) {
        this.entradaEn = entradaNueva;
        this.salidaEn = salidaNueva;
        this.fechaLaboral = fechaLaboralNueva;
    }

    /** Marca la jornada como anulada. No se borra: queda el rastro con autor y motivo. */
    public void anular(Instant cuando, Long usuarioId, String motivo) {
        this.anuladoEn = cuando;
        this.anuladoPorId = usuarioId;
        this.motivoAnulacion = motivo;
    }
}
