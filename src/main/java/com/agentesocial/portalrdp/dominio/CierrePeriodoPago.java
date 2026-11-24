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
 * Pago congelado de un empleado dentro de un cierre de periodo. Tabla
 * "cierre_periodo_pago" (V16).
 */
@Entity
@Table(name = "cierre_periodo_pago")
public class CierrePeriodoPago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cierre_id", nullable = false)
    private CierrePeriodo cierre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empleado_id", nullable = false)
    private Empleado empleado;

    @Column(name = "monto_centavos", nullable = false)
    private long montoCentavos;

    protected CierrePeriodoPago() {
        // requerido por JPA
    }

    public CierrePeriodoPago(CierrePeriodo cierre, Empleado empleado, long montoCentavos) {
        this.cierre = cierre;
        this.empleado = empleado;
        this.montoCentavos = montoCentavos;
    }

    public Long getId() {
        return id;
    }

    public CierrePeriodo getCierre() {
        return cierre;
    }

    public Empleado getEmpleado() {
        return empleado;
    }

    public long getMontoCentavos() {
        return montoCentavos;
    }
}
