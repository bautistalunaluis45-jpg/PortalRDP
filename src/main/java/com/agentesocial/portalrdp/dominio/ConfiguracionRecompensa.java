package com.agentesocial.portalrdp.dominio;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Configuracion global del sistema de recompensas (fila unica, id = 1). Define
 * cuantas centesimas de hora trabajadas valen 1 credito de 1 hora de vacaciones
 * y si la acumulacion esta activa. Tabla "recompensa_config" (V23).
 */
@Entity
@Table(name = "recompensa_config")
public class ConfiguracionRecompensa {

    /** Fila unica: siempre 1. */
    public static final long ID = 1L;

    @Id
    private Long id;

    @Column(name = "centesimas_por_credito", nullable = false)
    private int centesimasPorCredito;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "actualizado_en")
    private Instant actualizadoEn;

    @Column(name = "actualizado_por_id")
    private Long actualizadoPorId;

    protected ConfiguracionRecompensa() {
        // requerido por JPA
    }

    public ConfiguracionRecompensa(int centesimasPorCredito) {
        this.id = ID;
        this.centesimasPorCredito = centesimasPorCredito;
        this.activo = true;
    }

    public Long getId() {
        return id;
    }

    public int getCentesimasPorCredito() {
        return centesimasPorCredito;
    }

    public boolean isActivo() {
        return activo;
    }

    /** Aplica un cambio de configuracion dejando rastro de autor e instante. */
    public void actualizar(int centesimasPorCredito, boolean activo, Instant cuando, Long usuarioId) {
        this.centesimasPorCredito = centesimasPorCredito;
        this.activo = activo;
        this.actualizadoEn = cuando;
        this.actualizadoPorId = usuarioId;
    }
}
