package com.agentesocial.portalrdp.dominio;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Concesión de acceso: un usuario tiene un nivel sobre un módulo. Cada fila es
 * una función independiente (ver {@link NivelAcceso}). La ausencia de filas de un
 * módulo = sin acceso a ese módulo. Tabla "acceso_modulo" (V21).
 */
@Entity
@Table(name = "acceso_modulo",
        uniqueConstraints = @UniqueConstraint(name = "uq_acceso_modulo",
                columnNames = {"usuario_id", "modulo", "nivel"}))
public class AccesoModulo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Modulo modulo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NivelAcceso nivel;

    protected AccesoModulo() {
        // requerido por JPA
    }

    public AccesoModulo(Usuario usuario, Modulo modulo, NivelAcceso nivel) {
        this.usuario = usuario;
        this.modulo = modulo;
        this.nivel = nivel;
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Modulo getModulo() {
        return modulo;
    }

    public NivelAcceso getNivel() {
        return nivel;
    }
}
