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
import jakarta.persistence.Table;

/**
 * Un asiento del libro mayor de vacaciones. {@code centesimas} en positivo suma al
 * saldo (ACUMULACION / AJUSTE) y en negativo lo resta (CANJE). No se borra: un
 * movimiento se anula (p. ej. el empleado cancela un canje y recupera sus horas).
 * El saldo es la suma de las centesimas de los movimientos no anulados.
 * Tabla "movimiento_vacaciones" (V23).
 */
@Entity
@Table(name = "movimiento_vacaciones")
public class MovimientoVacaciones {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empleado_id", nullable = false)
    private Empleado empleado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoMovimientoVacaciones tipo;

    @Column(nullable = false)
    private int centesimas;

    /** Dia de vacaciones al que se imputa el canje (null en acumulaciones/ajustes). */
    @Column(name = "fecha_vacacion")
    private LocalDate fechaVacacion;

    @Column(length = 300)
    private String nota;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "creado_por_id")
    private Long creadoPorId;

    @Column(name = "anulado_en")
    private Instant anuladoEn;

    @Column(name = "anulado_por_id")
    private Long anuladoPorId;

    protected MovimientoVacaciones() {
        // requerido por JPA
    }

    private MovimientoVacaciones(Empleado empleado, TipoMovimientoVacaciones tipo, int centesimas,
                                 LocalDate fechaVacacion, String nota, Instant creadoEn, Long creadoPorId) {
        this.empleado = empleado;
        this.tipo = tipo;
        this.centesimas = centesimas;
        this.fechaVacacion = fechaVacacion;
        this.nota = nota;
        this.creadoEn = creadoEn;
        this.creadoPorId = creadoPorId;
    }

    /** Recompensa ganada por horas trabajadas (suma al saldo). */
    public static MovimientoVacaciones acumulacion(Empleado empleado, int centesimas, String nota, Instant cuando) {
        return new MovimientoVacaciones(empleado, TipoMovimientoVacaciones.ACUMULACION, centesimas, null, nota, cuando, null);
    }

    /** Canje de vacaciones de un empleado (resta del saldo; centesimas negativas). */
    public static MovimientoVacaciones canje(Empleado empleado, int centesimas, LocalDate fechaVacacion,
                                             String nota, Instant cuando) {
        return new MovimientoVacaciones(empleado, TipoMovimientoVacaciones.CANJE, -Math.abs(centesimas),
                fechaVacacion, nota, cuando, empleado.getUsuario().getId());
    }

    /** Ajuste manual de un administrador (positivo o negativo). */
    public static MovimientoVacaciones ajuste(Empleado empleado, int centesimas, String nota,
                                              Instant cuando, Long actorId) {
        return new MovimientoVacaciones(empleado, TipoMovimientoVacaciones.AJUSTE, centesimas, null, nota, cuando, actorId);
    }

    public Long getId() {
        return id;
    }

    public Empleado getEmpleado() {
        return empleado;
    }

    public TipoMovimientoVacaciones getTipo() {
        return tipo;
    }

    public int getCentesimas() {
        return centesimas;
    }

    public LocalDate getFechaVacacion() {
        return fechaVacacion;
    }

    public String getNota() {
        return nota;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Instant getAnuladoEn() {
        return anuladoEn;
    }

    public boolean estaAnulado() {
        return anuladoEn != null;
    }

    public boolean esCanje() {
        return tipo == TipoMovimientoVacaciones.CANJE;
    }

    /** Marca el movimiento como anulado (deja rastro del autor). */
    public void anular(Instant cuando, Long usuarioId) {
        this.anuladoEn = cuando;
        this.anuladoPorId = usuarioId;
    }
}
