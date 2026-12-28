package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.RegistroTiempo;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.MovimientoVacacionesRepository;
import com.agentesocial.portalrdp.repositorio.RegistroTiempoRepository;
import com.agentesocial.portalrdp.repositorio.TarifaEmpleadoRepository;

/**
 * Analítica personal del empleado ("Mis estadísticas"): sus horas e ingreso bruto
 * estimado por año/trimestre, el periodo de nómina en curso y su saldo de vacaciones.
 *
 * <p>El costo e ingreso se toman periodo a periodo del mismo cálculo que la nómina
 * ({@link NominaService#costosDePeriodo}), filtrando al empleado, de modo que lo que
 * ve cuadra exactamente con lo que la empresa le paga (horas trabajadas + vacaciones
 * pagadas, a su tarifa vigente en cada periodo).
 */
@Service
public class AnalisisPersonalService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EmpleadoService empleadoService;
    private final RegistroTiempoRepository registroRepository;
    private final MovimientoVacacionesRepository movimientoRepository;
    private final TarifaEmpleadoRepository tarifaRepository;
    private final NominaService nominaService;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public AnalisisPersonalService(EmpleadoService empleadoService,
                                   RegistroTiempoRepository registroRepository,
                                   MovimientoVacacionesRepository movimientoRepository,
                                   TarifaEmpleadoRepository tarifaRepository,
                                   NominaService nominaService,
                                   PropiedadesAsistencia propiedades,
                                   Clock reloj) {
        this.empleadoService = empleadoService;
        this.registroRepository = registroRepository;
        this.movimientoRepository = movimientoRepository;
        this.tarifaRepository = tarifaRepository;
        this.nominaService = nominaService;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @Transactional
    public MisEstadisticasVista miAnalisis(Long usuarioId, Integer anioParam, Integer qParam) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        Long empId = empleado.getId();
        String moneda = propiedades.getMonedaPorDefecto();
        LocalDate ini0 = propiedades.getPeriodoInicio();
        int dias = propiedades.getPeriodoDias();
        ZoneId zona = ZoneId.of(propiedades.getZonaHorariaPorDefecto());
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), zona);

        int anio = AnalisisService.anioValido(anioParam, hoy.getYear());
        Integer q = (qParam != null && qParam >= 1 && qParam <= 4) ? qParam : null;
        int qSel = q != null ? q : 0;

        // Alcance (año completo o un trimestre).
        LocalDate anioInicio = LocalDate.of(anio, 1, 1);
        LocalDate anioFin = LocalDate.of(anio, 12, 31);
        LocalDate scopeStart;
        LocalDate scopeEnd;
        String etiqueta;
        if (q == null) {
            scopeStart = anioInicio;
            scopeEnd = anioFin;
            etiqueta = "Año " + anio;
        } else {
            int mes = (q - 1) * 3 + 1;
            scopeStart = LocalDate.of(anio, mes, 1);
            scopeEnd = scopeStart.plusMonths(3).minusDays(1);
            etiqueta = "Q" + q + " " + anio;
        }

        // Periodos de nómina cuyo INICIO cae en el año.
        List<PeriodoNomina> periodosAnio = new ArrayList<>();
        PeriodoNomina p = PeriodoNomina.de(anioFin, ini0, dias);
        while (!p.inicio().isBefore(anioInicio)) {
            if (p.inicio().getYear() == anio) {
                periodosAnio.add(p);
            }
            p = PeriodoNomina.de(p.inicio().minusDays(1), ini0, dias);
        }

        long scopeCentavos = 0;
        long scopeCentesimas = 0;
        int periodosEnScope = 0;
        Map<Integer, long[]> porTrimestre = new HashMap<>(); // q -> {centavos, centesimas}
        for (PeriodoNomina per : periodosAnio) {
            int qPer = (per.inicio().getMonthValue() - 1) / 3 + 1;
            boolean enScope = q == null || qPer == q;
            if (enScope) {
                periodosEnScope++;
            }
            for (CostoEmpleadoPeriodo c : nominaService.costosDePeriodo(per)) {
                if (!c.empleadoId().equals(empId) || (c.pagoCentavos() == 0 && c.centesimas() == 0)) {
                    continue;
                }
                long[] t = porTrimestre.computeIfAbsent(qPer, k -> new long[2]);
                t[0] += c.pagoCentavos();
                t[1] += c.centesimas();
                if (enScope) {
                    scopeCentavos += c.pagoCentavos();
                    scopeCentesimas += c.centesimas();
                }
            }
        }

        // Días trabajados y promedio por día en el alcance (solo jornadas con salida).
        TreeSet<LocalDate> diasConJornada = new TreeSet<>();
        long trabajadoCent = 0;
        for (RegistroTiempo r : registroRepository
                .findByEmpleado_IdAndFechaLaboralBetweenAndAnuladoEnIsNullOrderByEntradaEnAsc(
                        empId, scopeStart, scopeEnd)) {
            if (r.getSalidaEn() == null) {
                continue;
            }
            diasConJornada.add(r.getFechaLaboral());
            trabajadoCent += Horas.centesimas(java.time.Duration.between(r.getEntradaEn(), r.getSalidaEn()));
        }
        int diasTrabajados = diasConJornada.size();
        long promedioDiaCent = diasTrabajados > 0 ? Math.round((double) trabajadoCent / diasTrabajados) : 0;

        long tarifaEfectivaCentavos = scopeCentesimas > 0
                ? Math.round(scopeCentavos * 100.0 / scopeCentesimas) : 0;
        boolean tieneTarifa = !tarifaRepository.findByEmpleado_IdOrderByVigenteDesdeDesc(empId).isEmpty();

        // Periodo de nómina en curso.
        PeriodoNomina actual = nominaService.periodoDe(hoy);
        long actualCent = 0;
        for (CostoEmpleadoPeriodo c : nominaService.costosDePeriodo(actual)) {
            if (c.empleadoId().equals(empId)) {
                actualCent = c.centesimas();
                break;
            }
        }
        EstimadoPeriodo estActual = nominaService.estimadoEmpleado(empId, hoy, actualCent);
        String periodoActualIngreso = estActual.generadoTexto() != null
                ? estActual.generadoTexto() : (tieneTarifa ? moneda(0, moneda) : "Sin tarifa");

        // Saldo de vacaciones.
        long saldoVacCent = movimientoRepository.saldoCentesimas(empId);

        // Tendencia: los 4 trimestres del año (siempre), para comparar.
        long maxTri = 0;
        for (long[] t : porTrimestre.values()) {
            maxTri = Math.max(maxTri, t[0]);
        }
        List<TrimestreCostoVista> trimestres = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            long[] t = porTrimestre.getOrDefault(i, new long[2]);
            trimestres.add(new TrimestreCostoVista(i, "T" + i + " " + anio,
                    moneda(t[0], moneda), Horas.texto(t[1]), pct(t[0], maxTri)));
        }

        List<Integer> anios = aniosDisponibles(anio, hoy.getYear());

        return new MisEstadisticasVista(
                anio, anios, qSel, etiqueta, periodosEnScope, tieneTarifa,
                Horas.texto(scopeCentesimas),
                tieneTarifa ? moneda(scopeCentavos, moneda) : "Sin tarifa",
                diasTrabajados,
                Horas.texto(promedioDiaCent),
                tieneTarifa ? moneda(tarifaEfectivaCentavos, moneda) + "/h" : "—",
                FECHA.format(actual.inicio()) + " – " + FECHA.format(actual.fin()),
                Horas.texto(actualCent),
                periodoActualIngreso,
                estActual.cerrado(),
                Horas.texto(saldoVacCent),
                trimestres);
    }

    // --- Internos ---

    private List<Integer> aniosDisponibles(int anioSel, int anioActual) {
        LocalDate primera = registroRepository.primeraFechaLaboral();
        int desde = primera != null ? primera.getYear() : anioActual;
        int lo = Math.min(Math.min(desde, anioSel), anioActual);
        int hi = Math.max(anioActual, anioSel);
        List<Integer> anios = new ArrayList<>();
        for (int a = hi; a >= lo; a--) {
            anios.add(a);
        }
        return anios;
    }

    private static int pct(long parte, long total) {
        return total > 0 ? (int) Math.min(100, Math.round(parte * 100.0 / total)) : 0;
    }

    private static String moneda(long centavos, String moneda) {
        return "$" + String.format(Locale.US, "%,.2f", centavos / 100.0) + " " + moneda;
    }
}
