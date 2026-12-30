package com.agentesocial.portalrdp.dominio;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Estado de revisión de la nómina de un empleado en un periodo: si el encargado la
 * verificó (revisó y confirmó) y si el pago ya se realizó. El pago requiere
 * verificación previa. Tabla "verificacion_nomina" (V28).
 */
@Entity
@Table(name = "verificacion_nomina")
public class VerificacionNomina {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empleado_id", nullable = false)
    private Long empleadoId;

    @Column(name = "periodo_inicio", nullable = false)
    private LocalDate periodoInicio;

    @Column(name = "verificado_en")
    private Instant verificadoEn;

    @Column(name = "verificado_por_id")
    private Long verificadoPorId;

    @Column(name = "pagado_en")
    private Instant pagadoEn;

    @Column(name = "pagado_por_id")
    private Long pagadoPorId;

    protected VerificacionNomina() {
        // requerido por JPA
    }

    public VerificacionNomina(Long empleadoId, LocalDate periodoInicio) {
        this.empleadoId = empleadoId;
        this.periodoInicio = periodoInicio;
    }

    public boolean estaVerificado() {
        return verificadoEn != null;
    }

    public boolean estaPagado() {
        return pagadoEn != null;
    }

    public void verificar(Instant cuando, Long actorId) {
        this.verificadoEn = cuando;
        this.verificadoPorId = actorId;
    }

    /** Quita la verificación; al hacerlo también se cancela el pago (lo requiere). */
    public void desverificar() {
        this.verificadoEn = null;
        this.verificadoPorId = null;
        this.pagadoEn = null;
        this.pagadoPorId = null;
    }

    public void pagar(Instant cuando, Long actorId) {
        this.pagadoEn = cuando;
        this.pagadoPorId = actorId;
    }

    public void despagar() {
        this.pagadoEn = null;
        this.pagadoPorId = null;
    }

    public Long getId() {
        return id;
    }

    public Long getEmpleadoId() {
        return empleadoId;
    }

    public LocalDate getPeriodoInicio() {
        return periodoInicio;
    }

    public Instant getVerificadoEn() {
        return verificadoEn;
    }

    public Instant getPagadoEn() {
        return pagadoEn;
    }
}
