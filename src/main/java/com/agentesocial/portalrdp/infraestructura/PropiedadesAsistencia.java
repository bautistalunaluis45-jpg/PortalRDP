package com.agentesocial.portalrdp.infraestructura;

import java.time.LocalDate;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuracion del modulo de asistencia (prefijo "portal.asistencia"). En el
 * portal mono-empresa esto es, en la practica, la "configuracion de la empresa":
 * un unico juego de valores por defecto. Mas adelante podra afinarse por empleado.
 */
@ConfigurationProperties(prefix = "portal.asistencia")
public class PropiedadesAsistencia {

    /** Zona horaria por defecto al provisionar un empleado nuevo (Salt Lake City, Utah). */
    private String zonaHorariaPorDefecto = "America/Denver";

    /** Limite de minutos por dia por defecto. 0 = sin limite. */
    private int limiteDiarioMinPorDefecto = 0;

    /** Si la empresa pide reporte diario de los dias trabajados (fase C). */
    private boolean requerirReporteDiario = false;

    /** Si se permiten los registros de llegada (check-ins) (fase D). */
    private boolean permitirCheckins = true;

    /** Si una llegada debe estar dentro de una zona de trabajo para aceptarse (fase D). */
    private boolean exigirSitioEnLlegada = false;

    /** Nomina (fase E): fecha de inicio del primer periodo (un lunes). */
    private LocalDate periodoInicio = LocalDate.of(2026, 9, 21);

    /** Duracion de cada periodo de nomina, en dias. */
    private int periodoDias = 14;

    /** Moneda en que se expresan los pagos. */
    private String monedaPorDefecto = "USD";

    public String getZonaHorariaPorDefecto() {
        return zonaHorariaPorDefecto;
    }

    public void setZonaHorariaPorDefecto(String zonaHorariaPorDefecto) {
        this.zonaHorariaPorDefecto = zonaHorariaPorDefecto;
    }

    public int getLimiteDiarioMinPorDefecto() {
        return limiteDiarioMinPorDefecto;
    }

    public void setLimiteDiarioMinPorDefecto(int limiteDiarioMinPorDefecto) {
        this.limiteDiarioMinPorDefecto = limiteDiarioMinPorDefecto;
    }

    public boolean isRequerirReporteDiario() {
        return requerirReporteDiario;
    }

    public void setRequerirReporteDiario(boolean requerirReporteDiario) {
        this.requerirReporteDiario = requerirReporteDiario;
    }

    public boolean isPermitirCheckins() {
        return permitirCheckins;
    }

    public void setPermitirCheckins(boolean permitirCheckins) {
        this.permitirCheckins = permitirCheckins;
    }

    public boolean isExigirSitioEnLlegada() {
        return exigirSitioEnLlegada;
    }

    public void setExigirSitioEnLlegada(boolean exigirSitioEnLlegada) {
        this.exigirSitioEnLlegada = exigirSitioEnLlegada;
    }

    public LocalDate getPeriodoInicio() {
        return periodoInicio;
    }

    public void setPeriodoInicio(LocalDate periodoInicio) {
        this.periodoInicio = periodoInicio;
    }

    public int getPeriodoDias() {
        return periodoDias;
    }

    public void setPeriodoDias(int periodoDias) {
        this.periodoDias = periodoDias;
    }

    public String getMonedaPorDefecto() {
        return monedaPorDefecto;
    }

    public void setMonedaPorDefecto(String monedaPorDefecto) {
        this.monedaPorDefecto = monedaPorDefecto;
    }
}
