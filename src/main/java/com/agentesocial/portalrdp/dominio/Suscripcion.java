package com.agentesocial.portalrdp.dominio;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * Una suscripción o licencia de software de la empresa. El costo se guarda por
 * CICLO (mensual/trimestral/anual) y puede ser monto fijo o precio por asiento ×
 * asientos. Tabla "suscripcion" (V24). Módulo Finanzas.
 */
@Entity
@Table(name = "suscripcion")
public class Suscripcion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(length = 120)
    private String proveedor;

    @Column(length = 60)
    private String categoria;

    @Enumerated(EnumType.STRING)
    @Column(name = "modelo_costo", nullable = false, length = 20)
    private ModeloCostoSuscripcion modeloCosto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CicloFacturacion ciclo;

    /** Importe por ciclo cuando el modelo es MONTO_FIJO. */
    @Column(name = "monto_centavos", nullable = false)
    private long montoCentavos;

    /** Precio por asiento y ciclo cuando el modelo es POR_ASIENTO. */
    @Column(name = "precio_asiento_centavos", nullable = false)
    private long precioAsientoCentavos;

    @Column(name = "asientos_comprados", nullable = false)
    private int asientosComprados;

    @Column(name = "asientos_usados", nullable = false)
    private int asientosUsados;

    @Column(nullable = false, length = 3)
    private String moneda = "USD";

    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    @Column(name = "fecha_renovacion")
    private LocalDate fechaRenovacion;

    @Column(nullable = false)
    private boolean activa = true;

    /** Se renueva sola (el cargo es un compromiso económico mientras siga activa). */
    @Column(name = "renovacion_automatica", nullable = false)
    private boolean renovacionAutomatica = false;

    /** Correo/cuenta asociada a la suscripción (no secreto). */
    @Column(length = 200)
    private String correo;

    /** Contraseña de la cuenta, cifrada con AES-GCM. Nula si no se capturó. */
    @Column(name = "credencial_cifrada")
    private byte[] credencialCifrada;

    @Column(length = 300)
    private String nota;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    @Column(name = "creado_por_id")
    private Long creadoPorId;

    protected Suscripcion() {
        // requerido por JPA
    }

    public Suscripcion(String nombre, ModeloCostoSuscripcion modeloCosto, CicloFacturacion ciclo, String moneda,
                       Long creadoPorId) {
        this.nombre = nombre;
        this.modeloCosto = modeloCosto;
        this.ciclo = ciclo;
        this.moneda = moneda;
        this.activa = true;
        this.creadoPorId = creadoPorId;
    }

    @PrePersist
    void alCrear() {
        Instant ahora = Instant.now();
        this.creadoEn = ahora;
        this.actualizadoEn = ahora;
    }

    @PreUpdate
    void alActualizar() {
        this.actualizadoEn = Instant.now();
    }

    /** Importe que se paga en un ciclo (según el modelo de costo). */
    public long costoPorCicloCentavos() {
        return modeloCosto == ModeloCostoSuscripcion.POR_ASIENTO
                ? precioAsientoCentavos * asientosComprados
                : montoCentavos;
    }

    /** Costo normalizado a un mes (para comparar y sumar entre ciclos distintos). */
    public long costoMensualCentavos() {
        return Math.round((double) costoPorCicloCentavos() / ciclo.meses());
    }

    /** Costo anualizado (12 meses). */
    public long costoAnualCentavos() {
        return costoMensualCentavos() * 12L;
    }

    public boolean porAsiento() {
        return modeloCosto == ModeloCostoSuscripcion.POR_ASIENTO;
    }

    /** Asientos sin usar (solo tiene sentido en el modelo por asiento). */
    public int asientosLibres() {
        return Math.max(0, asientosComprados - asientosUsados);
    }

    /** Costo mensual de los asientos sin usar (desperdicio estimado), 0 si no es por asiento. */
    public long desperdicioMensualCentavos() {
        if (!porAsiento() || asientosComprados <= 0) {
            return 0;
        }
        long porAsientoMensual = Math.round((double) precioAsientoCentavos / ciclo.meses());
        return porAsientoMensual * asientosLibres();
    }

    // --- Mutadores para altas/ediciones ---

    public void editar(String nombre, String proveedor, String categoria, ModeloCostoSuscripcion modeloCosto,
                       CicloFacturacion ciclo, long montoCentavos, long precioAsientoCentavos,
                       int asientosComprados, int asientosUsados, String moneda,
                       LocalDate fechaInicio, LocalDate fechaRenovacion, boolean activa,
                       boolean renovacionAutomatica, String correo, String nota) {
        this.nombre = nombre;
        this.proveedor = proveedor;
        this.categoria = categoria;
        this.modeloCosto = modeloCosto;
        this.ciclo = ciclo;
        this.montoCentavos = montoCentavos;
        this.precioAsientoCentavos = precioAsientoCentavos;
        this.asientosComprados = asientosComprados;
        this.asientosUsados = asientosUsados;
        this.moneda = moneda;
        this.fechaInicio = fechaInicio;
        this.fechaRenovacion = fechaRenovacion;
        this.activa = activa;
        this.renovacionAutomatica = renovacionAutomatica;
        this.correo = correo;
        this.nota = nota;
    }

    public boolean isRenovacionAutomatica() {
        return renovacionAutomatica;
    }

    public String getCorreo() {
        return correo;
    }

    public byte[] getCredencialCifrada() {
        return credencialCifrada;
    }

    public void setCredencialCifrada(byte[] credencialCifrada) {
        this.credencialCifrada = credencialCifrada;
    }

    public boolean tieneCredencial() {
        return credencialCifrada != null && credencialCifrada.length > 0;
    }

    /**
     * ¿Es un cargo recurrente vigente? Una suscripción NO automática cuya fecha de
     * renovación ya pasó se considera vencida (dejará de cobrarse si no se renueva),
     * por lo que no cuenta como gasto recurrente.
     */
    public boolean vencidaSinAutorenovar(LocalDate hoy) {
        return !renovacionAutomatica && fechaRenovacion != null && fechaRenovacion.isBefore(hoy);
    }

    public boolean recurrenteVigente(LocalDate hoy) {
        return activa && !vencidaSinAutorenovar(hoy);
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getProveedor() {
        return proveedor;
    }

    public String getCategoria() {
        return categoria;
    }

    public ModeloCostoSuscripcion getModeloCosto() {
        return modeloCosto;
    }

    public CicloFacturacion getCiclo() {
        return ciclo;
    }

    public long getMontoCentavos() {
        return montoCentavos;
    }

    public long getPrecioAsientoCentavos() {
        return precioAsientoCentavos;
    }

    public int getAsientosComprados() {
        return asientosComprados;
    }

    public int getAsientosUsados() {
        return asientosUsados;
    }

    public String getMoneda() {
        return moneda;
    }

    public LocalDate getFechaInicio() {
        return fechaInicio;
    }

    public LocalDate getFechaRenovacion() {
        return fechaRenovacion;
    }

    public boolean isActiva() {
        return activa;
    }

    public String getNota() {
        return nota;
    }
}
