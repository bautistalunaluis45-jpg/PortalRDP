package com.agentesocial.portalrdp.dominio;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * Datos de contacto y pago de un empleado (apartado "Contactos", solo admin). El
 * número de cuenta se guarda cifrado (AES-GCM). Tabla "contacto_empleado" (V29).
 */
@Entity
@Table(name = "contacto_empleado")
public class ContactoEmpleado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empleado_id", nullable = false, unique = true)
    private Empleado empleado;

    @Column(length = 80)
    private String pais;

    @Column(name = "nombre_legal", length = 120)
    private String nombreLegal;

    @Column(length = 120)
    private String apellido;

    @Column(name = "numero_cuenta_cifrado")
    private byte[] numeroCuentaCifrado;

    @Column(length = 300)
    private String direccion;

    private LocalDate cumpleanos;

    @Column(name = "info_pago", length = 300)
    private String infoPago;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    @Column(name = "actualizado_por_id")
    private Long actualizadoPorId;

    protected ContactoEmpleado() {
        // requerido por JPA
    }

    public ContactoEmpleado(Empleado empleado) {
        this.empleado = empleado;
    }

    @PrePersist
    @PreUpdate
    void sellar() {
        this.actualizadoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Empleado getEmpleado() {
        return empleado;
    }

    public String getPais() {
        return pais;
    }

    public void setPais(String pais) {
        this.pais = pais;
    }

    public String getNombreLegal() {
        return nombreLegal;
    }

    public void setNombreLegal(String nombreLegal) {
        this.nombreLegal = nombreLegal;
    }

    public String getApellido() {
        return apellido;
    }

    public void setApellido(String apellido) {
        this.apellido = apellido;
    }

    public byte[] getNumeroCuentaCifrado() {
        return numeroCuentaCifrado;
    }

    public void setNumeroCuentaCifrado(byte[] numeroCuentaCifrado) {
        this.numeroCuentaCifrado = numeroCuentaCifrado;
    }

    public boolean tieneCuenta() {
        return numeroCuentaCifrado != null && numeroCuentaCifrado.length > 0;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public LocalDate getCumpleanos() {
        return cumpleanos;
    }

    public void setCumpleanos(LocalDate cumpleanos) {
        this.cumpleanos = cumpleanos;
    }

    public String getInfoPago() {
        return infoPago;
    }

    public void setInfoPago(String infoPago) {
        this.infoPago = infoPago;
    }

    public void setActualizadoPorId(Long actualizadoPorId) {
        this.actualizadoPorId = actualizadoPorId;
    }
}
