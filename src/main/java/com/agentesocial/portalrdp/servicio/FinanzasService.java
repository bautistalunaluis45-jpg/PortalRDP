package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;

/**
 * Resumen del módulo Finanzas: une el costo de mano de obra (OnTheClock) con el
 * gasto en suscripciones para dar la foto del gasto total de la empresa.
 */
@Service
public class FinanzasService {

    private final AnalisisService analisisService;
    private final SuscripcionService suscripcionService;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public FinanzasService(AnalisisService analisisService, SuscripcionService suscripcionService,
                           PropiedadesAsistencia propiedades, Clock reloj) {
        this.analisisService = analisisService;
        this.suscripcionService = suscripcionService;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public ResumenFinanzasVista resumen() {
        String moneda = propiedades.getMonedaPorDefecto();
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), ZoneId.of(propiedades.getZonaHorariaPorDefecto()));
        int anio = hoy.getYear();

        // Mano de obra del año a la fecha y su ritmo anualizado.
        long laborAnio = analisisService.costoLaborAnioALaFechaCentavos(anio);
        int mesesTranscurridos = Math.max(1, hoy.getMonthValue());
        long laborAnualizado = Math.round(laborAnio * 12.0 / mesesTranscurridos);

        // Suscripciones.
        long suscMensual = suscripcionService.gastoMensualCentavos();
        long suscAnual = suscMensual * 12L;
        long desperdicio = suscripcionService.desperdicioMensualCentavos();

        long totalAnual = laborAnualizado + suscAnual;
        int laborPct = totalAnual > 0 ? (int) Math.round(laborAnualizado * 100.0 / totalAnual) : 0;
        int softwarePct = totalAnual > 0 ? (int) Math.round(suscAnual * 100.0 / totalAnual) : 0;

        return new ResumenFinanzasVista(
                anio,
                moneda(totalAnual, moneda),
                moneda(laborAnio, moneda),
                moneda(laborAnualizado, moneda),
                moneda(suscMensual, moneda),
                moneda(suscAnual, moneda),
                laborPct,
                softwarePct,
                moneda(desperdicio, moneda),
                suscripcionService.activas());
    }

    private static String moneda(long centavos, String moneda) {
        return "$" + String.format(Locale.US, "%,.2f", centavos / 100.0) + " " + moneda;
    }
}
