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
import jakarta.persistence.Table;

/**
 * Tarifa de un empleado vigente desde una fecha. El historial se conserva: para
 * cambiar la paga se agrega una tarifa nueva con otra fecha de vigencia. La tarifa
 * aplicable a un periodo es la de mayor vigente_desde <= fin del periodo.
 * Tabla "tarifa_empleado" (V16).
 */
@Entity
@Table(name = "tarifa_empleado")
public class TarifaEmpleado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empleado_id", nullable = false)
    private Empleado empleado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoTarifa tipo;

    @Column(name = "monto_centavos", nullable = false)
    private long montoCentavos;

    @Column(name = "vigente_desde", nullable = false)
    private LocalDate vigenteDesde;

    @Column(name = "creado_por_id")
    private Long creadoPorId;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected TarifaEmpleado() {
        // requerido por JPA
    }

    public TarifaEmpleado(Empleado empleado, TipoTarifa tipo, long montoCentavos,
                          LocalDate vigenteDesde, Long creadoPorId) {
        this.empleado = empleado;
        this.tipo = tipo;
        this.montoCentavos = montoCentavos;
        this.vigenteDesde = vigenteDesde;
        this.creadoPorId = creadoPorId;
    }

    @PrePersist
    void alCrear() {
        this.creadoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Empleado getEmpleado() {
        return empleado;
    }

    public TipoTarifa getTipo() {
        return tipo;
    }

    public long getMontoCentavos() {
        return montoCentavos;
    }

    public LocalDate getVigenteDesde() {
        return vigenteDesde;
    }

    public Long getCreadoPorId() {
        return creadoPorId;
    }
}
