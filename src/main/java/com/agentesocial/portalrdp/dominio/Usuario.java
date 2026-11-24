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

/**
 * Usuario del portal. El acceso es con Google Workspace: no hay contrasena.
 * El correo se guarda en minusculas. Tabla "usuario" (V1).
 */
@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false, unique = true)
    private String correo;

    /** Identificador estable de la cuenta de Google (claim "sub"); nulo hasta el primer login. */
    @Column(name = "google_sub", unique = true)
    private String googleSub;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "departamento_id", nullable = false)
    private Departamento departamento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rol rol;

    @Column(nullable = false)
    private boolean activo = true;

    /**
     * IP de Tailscale fija del dispositivo del empleado. Si una sesión RDP entra con esta IP de
     * origen, el back la atribuye a este usuario aunque no se haya lanzado desde el portal (V20).
     * Nula = sin asignar. Única entre usuarios cuando no es nula.
     */
    @Column(name = "ip_tailscale", length = 64)
    private String ipTailscale;

    protected Usuario() {
        // requerido por JPA
    }

    public Usuario(String nombre, String correo, Departamento departamento, Rol rol) {
        this.nombre = nombre;
        this.correo = correo;
        this.departamento = departamento;
        this.rol = rol;
        this.activo = true;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }

    public String getGoogleSub() {
        return googleSub;
    }

    public void setGoogleSub(String googleSub) {
        this.googleSub = googleSub;
    }

    public Departamento getDepartamento() {
        return departamento;
    }

    public void setDepartamento(Departamento departamento) {
        this.departamento = departamento;
    }

    public Rol getRol() {
        return rol;
    }

    public void setRol(Rol rol) {
        this.rol = rol;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public String getIpTailscale() {
        return ipTailscale;
    }

    public void setIpTailscale(String ipTailscale) {
        this.ipTailscale = ipTailscale;
    }
}
