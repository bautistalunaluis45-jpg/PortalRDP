package com.agentesocial.portalrdp.dominio;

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
 * Concesión de acceso a las credenciales de una suscripción a un usuario del portal.
 * Base para el futuro autorelleno de contraseñas por usuario. Tabla
 * "suscripcion_acceso" (V25).
 */
@Entity
@Table(name = "suscripcion_acceso")
public class SuscripcionAcceso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "suscripcion_id", nullable = false)
    private Suscripcion suscripcion;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    protected SuscripcionAcceso() {
        // requerido por JPA
    }

    public SuscripcionAcceso(Suscripcion suscripcion, Long usuarioId) {
        this.suscripcion = suscripcion;
        this.usuarioId = usuarioId;
    }

    public Long getId() {
        return id;
    }

    public Suscripcion getSuscripcion() {
        return suscripcion;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }
}
