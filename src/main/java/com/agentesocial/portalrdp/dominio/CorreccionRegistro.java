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
 * Registro inmutable de una correccion de jornada: guarda el antes y el despues
 * de entrada/salida, con autor y motivo. Solo insercion. Tabla "correccion_registro" (V13).
 */
@Entity
@Table(name = "correccion_registro")
public class CorreccionRegistro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registro_id", nullable = false)
    private RegistroTiempo registro;

    @Column(name = "corregido_por_id", nullable = false)
    private Long corregidoPorId;

    @Column(name = "entrada_anterior", nullable = false)
    private Instant entradaAnterior;

    @Column(name = "salida_anterior")
    private Instant salidaAnterior;

    @Column(name = "entrada_nueva", nullable = false)
    private Instant entradaNueva;

    @Column(name = "salida_nueva")
    private Instant salidaNueva;

    @Column(nullable = false, length = 300)
    private String motivo;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected CorreccionRegistro() {
        // requerido por JPA
    }

    public CorreccionRegistro(RegistroTiempo registro, Long corregidoPorId,
                              Instant entradaAnterior, Instant salidaAnterior,
                              Instant entradaNueva, Instant salidaNueva, String motivo) {
        this.registro = registro;
        this.corregidoPorId = corregidoPorId;
        this.entradaAnterior = entradaAnterior;
        this.salidaAnterior = salidaAnterior;
        this.entradaNueva = entradaNueva;
        this.salidaNueva = salidaNueva;
        this.motivo = motivo;
    }

    @PrePersist
    void alCrear() {
        this.creadoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public RegistroTiempo getRegistro() {
        return registro;
    }

    public Long getCorregidoPorId() {
        return corregidoPorId;
    }

    public Instant getEntradaAnterior() {
        return entradaAnterior;
    }

    public Instant getSalidaAnterior() {
        return salidaAnterior;
    }

    public Instant getEntradaNueva() {
        return entradaNueva;
    }

    public Instant getSalidaNueva() {
        return salidaNueva;
    }

    public String getMotivo() {
        return motivo;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }
}
