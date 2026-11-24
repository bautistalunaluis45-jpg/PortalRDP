package com.agentesocial.portalrdp.dominio;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Perfil laboral de un usuario del portal (relacion 1:1 con "usuario"). Es el
 * sujeto de la asistencia y, mas adelante, de la nomina. Se crea automaticamente
 * la primera vez que el usuario ficha. Tabla "empleado" (V12).
 */
@Entity
@Table(name = "empleado")
public class Empleado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;

    /** Codigo de empleado legible (opcional por ahora; se generara en una fase posterior). */
    @Column(length = 30, unique = true)
    private String codigo;

    @Column(name = "zona_horaria", nullable = false, length = 60)
    private String zonaHoraria;

    /** Limite de minutos trabajables por dia. Nulo = usa el valor global de configuracion. */
    @Column(name = "limite_diario_min")
    private Integer limiteDiarioMin;

    @Column(name = "fecha_alta", nullable = false)
    private LocalDate fechaAlta;

    @Column(nullable = false)
    private boolean activo = true;

    protected Empleado() {
        // requerido por JPA
    }

    public Empleado(Usuario usuario, String zonaHoraria, LocalDate fechaAlta) {
        this.usuario = usuario;
        this.zonaHoraria = zonaHoraria;
        this.fechaAlta = fechaAlta;
        this.activo = true;
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getZonaHoraria() {
        return zonaHoraria;
    }

    public void setZonaHoraria(String zonaHoraria) {
        this.zonaHoraria = zonaHoraria;
    }

    public Integer getLimiteDiarioMin() {
        return limiteDiarioMin;
    }

    public void setLimiteDiarioMin(Integer limiteDiarioMin) {
        this.limiteDiarioMin = limiteDiarioMin;
    }

    public LocalDate getFechaAlta() {
        return fechaAlta;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }
}
