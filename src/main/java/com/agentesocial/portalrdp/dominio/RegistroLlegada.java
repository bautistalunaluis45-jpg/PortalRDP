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
import jakarta.persistence.Table;

/**
 * Registro de llegada (check-in): el empleado marca su llegada con su ubicacion.
 * Guarda la zona coincidente (si la hay) y la distancia a esa zona. Se puede
 * anular (no se borra). Tabla "registro_llegada" (V15).
 */
@Entity
@Table(name = "registro_llegada")
public class RegistroLlegada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empleado_id", nullable = false)
    private Empleado empleado;

    @Column(name = "llegada_en", nullable = false)
    private Instant llegadaEn;

    @Column(name = "fecha_laboral", nullable = false)
    private LocalDate fechaLaboral;

    @Column(nullable = false)
    private double latitud;

    @Column(nullable = false)
    private double longitud;

    @Column(name = "precision_m")
    private Integer precisionM;

    /** Zona en la que cayó la llegada, si estaba dentro de alguna (nulo si fuera de zona). */
    @Column(name = "sitio_id")
    private Long sitioId;

    @Column(name = "zona_nombre", length = 120)
    private String zonaNombre;

    /** Distancia (m) a la zona más cercana al momento de la llegada. */
    @Column(name = "distancia_m")
    private Integer distanciaM;

    @Column(length = 300)
    private String nota;

    @Column(name = "anulado_en")
    private Instant anuladoEn;

    @Column(name = "anulado_por_id")
    private Long anuladoPorId;

    @Column(name = "motivo_anulacion", length = 300)
    private String motivoAnulacion;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected RegistroLlegada() {
        // requerido por JPA
    }

    public RegistroLlegada(Empleado empleado, Instant llegadaEn, LocalDate fechaLaboral,
                           double latitud, double longitud, Integer precisionM) {
        this.empleado = empleado;
        this.llegadaEn = llegadaEn;
        this.fechaLaboral = fechaLaboral;
        this.latitud = latitud;
        this.longitud = longitud;
        this.precisionM = precisionM;
    }

    @PrePersist
    void alCrear() {
        this.creadoEn = Instant.now();
    }

    /** Registra en qué zona cayó (o ninguna) y la distancia a la más cercana. */
    public void ubicarEn(Long sitioId, String zonaNombre, Integer distanciaM) {
        this.sitioId = sitioId;
        this.zonaNombre = zonaNombre;
        this.distanciaM = distanciaM;
    }

    public void anular(Instant cuando, Long usuarioId, String motivo) {
        this.anuladoEn = cuando;
        this.anuladoPorId = usuarioId;
        this.motivoAnulacion = motivo;
    }

    public Long getId() {
        return id;
    }

    public Empleado getEmpleado() {
        return empleado;
    }

    public Instant getLlegadaEn() {
        return llegadaEn;
    }

    public LocalDate getFechaLaboral() {
        return fechaLaboral;
    }

    public double getLatitud() {
        return latitud;
    }

    public double getLongitud() {
        return longitud;
    }

    public Integer getPrecisionM() {
        return precisionM;
    }

    public Long getSitioId() {
        return sitioId;
    }

    public String getZonaNombre() {
        return zonaNombre;
    }

    public Integer getDistanciaM() {
        return distanciaM;
    }

    public String getNota() {
        return nota;
    }

    public void setNota(String nota) {
        this.nota = nota;
    }

    public boolean estaAnulado() {
        return anuladoEn != null;
    }

    public String getMotivoAnulacion() {
        return motivoAnulacion;
    }
}
