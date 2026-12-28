package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.RegistroTiempo;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.RegistroTiempoRepository;

/**
 * Analítica de OnTheClock (solo administración global): costo y horas de la empresa
 * por AÑO fiscal, con drill a trimestre (Q1–Q4). KPIs (incluye FTE y burn rate),
 * ranking por departamento y por empleado, y tendencia de los 4 trimestres del año.
 *
 * <p>El costo se toma periodo a periodo del mismo cálculo que la nómina
 * ({@link NominaService#costosDePeriodo}), de modo que la analítica cuadra con lo que
 * realmente se paga (horas trabajadas + vacaciones pagadas). Cada periodo de nómina
 * se imputa al año/trimestre de su fecha de inicio.
 */
@Service
public class AnalisisService {

    /** Horas estándar de una semana a tiempo completo (para el equivalente FTE). */
    private static final double HORAS_SEMANA_FTE = 40.0;

    private final EmpleadoRepository empleadoRepository;
    private final RegistroTiempoRepository registroRepository;
    private final NominaService nominaService;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public AnalisisService(EmpleadoRepository empleadoRepository,
                           RegistroTiempoRepository registroRepository,
                           NominaService nominaService,
                           PropiedadesAsistencia propiedades,
                           Clock reloj) {
        this.empleadoRepository = empleadoRepository;
        this.registroRepository = registroRepository;
        this.nominaService = nominaService;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public AnalisisVista analizar(Integer anioParam, Integer qParam) {
        String moneda = propiedades.getMonedaPorDefecto();
        LocalDate ini0 = propiedades.getPeriodoInicio();
        int dias = propiedades.getPeriodoDias();
        ZoneId zona = ZoneId.of(propiedades.getZonaHorariaPorDefecto());
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), zona);

        int anio = anioValido(anioParam, hoy.getYear());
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

        // Nombre/departamento por empleado (una sola consulta).
        Map<Long, String> nombre = new HashMap<>();
        Map<Long, String> depto = new HashMap<>();
        for (Empleado e : empleadoRepository.listarConUsuario()) {
            nombre.put(e.getId(), e.getUsuario().getNombre());
            depto.put(e.getId(), e.getUsuario().getDepartamento() != null
                    ? e.getUsuario().getDepartamento().getNombre() : "Sin departamento");
        }

        // Periodos de nómina cuyo INICIO cae en el año (cubre el año completo y cualquier trimestre).
        List<PeriodoNomina> periodosAnio = new ArrayList<>();
        PeriodoNomina p = PeriodoNomina.de(anioFin, ini0, dias);
        while (!p.inicio().isBefore(anioInicio)) {
            if (p.inicio().getYear() == anio) {
                periodosAnio.add(p);
            }
            p = PeriodoNomina.de(p.inicio().minusDays(1), ini0, dias);
        }

        Map<Long, long[]> porEmpleado = new HashMap<>();      // empId -> {centavos, centesimas} (alcance)
        Map<Integer, long[]> porTrimestre = new HashMap<>();  // q -> {centavos, centesimas} (todo el año)
        int periodosEnScope = 0;
        for (PeriodoNomina per : periodosAnio) {
            int qPer = (per.inicio().getMonthValue() - 1) / 3 + 1;
            boolean enScope = q == null || qPer == q;
            if (enScope) {
                periodosEnScope++;
            }
            for (CostoEmpleadoPeriodo c : nominaService.costosDePeriodo(per)) {
                if (c.pagoCentavos() == 0 && c.centesimas() == 0) {
                    continue;
                }
                long[] t = porTrimestre.computeIfAbsent(qPer, k -> new long[2]);
                t[0] += c.pagoCentavos();
                t[1] += c.centesimas();
                if (enScope) {
                    long[] a = porEmpleado.computeIfAbsent(c.empleadoId(), k -> new long[2]);
                    a[0] += c.pagoCentavos();
                    a[1] += c.centesimas();
                }
            }
        }

        // --- Totales y KPIs del alcance ---
        long totalCentavos = 0;
        long totalCentesimas = 0;
        for (long[] a : porEmpleado.values()) {
            totalCentavos += a[0];
            totalCentesimas += a[1];
        }
        final long totalCosto = totalCentavos;
        int headcount = porEmpleado.size();
        long promedioCentavos = headcount > 0 ? Math.round((double) totalCentavos / headcount) : 0;
        long promedioCentesimas = headcount > 0 ? Math.round((double) totalCentesimas / headcount) : 0;
        long costoPorHoraCentavos = totalCentesimas > 0
                ? Math.round(totalCentavos * 100.0 / totalCentesimas) : 0;

        // Días transcurridos del alcance (hasta hoy si el periodo aún no termina) para FTE y burn rate.
        LocalDate finEfectivo = hoy.isBefore(scopeEnd) ? hoy : scopeEnd;
        long diasTranscurridos = finEfectivo.isBefore(scopeStart)
                ? 0 : ChronoUnit.DAYS.between(scopeStart, finEfectivo) + 1;
        long burnRateCentavos = diasTranscurridos > 0 ? Math.round((double) totalCentavos / diasTranscurridos) : 0;
        double horasEstandar = (diasTranscurridos / 7.0) * HORAS_SEMANA_FTE;
        double fte = horasEstandar > 0 ? (totalCentesimas / 100.0) / horasEstandar : 0;

        // --- Ranking de departamentos ---
        Map<String, long[]> deptoAgg = new HashMap<>(); // {centavos, centesimas, empleados}
        for (Map.Entry<Long, long[]> e : porEmpleado.entrySet()) {
            String d = depto.getOrDefault(e.getKey(), "Sin departamento");
            long[] a = deptoAgg.computeIfAbsent(d, k -> new long[3]);
            a[0] += e.getValue()[0];
            a[1] += e.getValue()[1];
            a[2] += 1;
        }
        List<DeptoCostoVista> departamentos = new ArrayList<>();
        deptoAgg.entrySet().stream()
                .sorted((x, y) -> Long.compare(y.getValue()[0], x.getValue()[0]))
                .forEach(en -> {
                    long[] a = en.getValue();
                    int emp = (int) a[2];
                    long prom = emp > 0 ? Math.round((double) a[0] / emp) : 0;
                    departamentos.add(new DeptoCostoVista(en.getKey(), moneda(a[0], moneda),
                            pct(a[0], totalCosto), Horas.texto(a[1]), emp, moneda(prom, moneda)));
                });

        // Días trabajados y horas trabajadas por empleado en el alcance (solo jornadas con
        // salida), para el promedio de horas por día del ranking.
        Map<Long, Set<LocalDate>> diasPorEmpleado = new HashMap<>();
        Map<Long, Long> trabajadoCentPorEmpleado = new HashMap<>();
        for (RegistroTiempo r : registroRepository
                .findByFechaLaboralBetweenAndSalidaEnIsNotNullAndAnuladoEnIsNull(scopeStart, scopeEnd)) {
            long id = r.getEmpleado().getId();
            diasPorEmpleado.computeIfAbsent(id, k -> new HashSet<>()).add(r.getFechaLaboral());
            trabajadoCentPorEmpleado.merge(id,
                    Horas.centesimas(Duration.between(r.getEntradaEn(), r.getSalidaEn())), Long::sum);
        }

        // --- Empleados por costo (todos los del alcance, de mayor a menor) ---
        List<EmpleadoCostoVista> topEmpleados = new ArrayList<>();
        porEmpleado.entrySet().stream()
                .sorted((x, y) -> Long.compare(y.getValue()[0], x.getValue()[0]))
                .forEach(en -> {
                    long[] a = en.getValue();
                    int diasTrab = diasPorEmpleado.getOrDefault(en.getKey(), Set.of()).size();
                    long promedioCent = diasTrab > 0
                            ? Math.round((double) trabajadoCentPorEmpleado.getOrDefault(en.getKey(), 0L) / diasTrab) : 0;
                    topEmpleados.add(new EmpleadoCostoVista(
                            nombre.getOrDefault(en.getKey(), "—"),
                            depto.getOrDefault(en.getKey(), "Sin departamento"),
                            moneda(a[0], moneda), pct(a[0], totalCosto), pctTexto(a[0], totalCosto),
                            Horas.texto(a[1]), Horas.texto(promedioCent)));
                });

        // --- Tendencia: los 4 trimestres del año (siempre), para comparar y escoger ---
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

        // Años disponibles para el selector.
        List<Integer> anios = aniosDisponibles(anio, hoy.getYear());

        String rangoTexto = etiqueta;

        return new AnalisisVista(anio, anios, qSel, rangoTexto, periodosEnScope,
                moneda(totalCentavos, moneda), Horas.texto(totalCentesimas),
                String.format(Locale.US, "%.1f", fte), moneda(burnRateCentavos, moneda),
                moneda(promedioCentavos, moneda), Horas.texto(promedioCentesimas),
                moneda(costoPorHoraCentavos, moneda), departamentos, topEmpleados, trimestres);
    }

    /**
     * Costo de mano de obra del año a la fecha (centavos): suma de los periodos cuyo
     * inicio cae en el año y ya comenzaron. Para el resumen del módulo Finanzas.
     */
    @Transactional(readOnly = true)
    public long costoLaborAnioALaFechaCentavos(int anio) {
        LocalDate ini0 = propiedades.getPeriodoInicio();
        int dias = propiedades.getPeriodoDias();
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), ZoneId.of(propiedades.getZonaHorariaPorDefecto()));
        LocalDate anioInicio = LocalDate.of(anio, 1, 1);
        LocalDate anioFin = LocalDate.of(anio, 12, 31);
        LocalDate tope = hoy.isBefore(anioFin) ? hoy : anioFin;

        long total = 0;
        PeriodoNomina p = PeriodoNomina.de(anioFin, ini0, dias);
        while (!p.inicio().isBefore(anioInicio)) {
            if (p.inicio().getYear() == anio && !p.inicio().isAfter(tope)) {
                for (CostoEmpleadoPeriodo c : nominaService.costosDePeriodo(p)) {
                    total += c.pagoCentavos();
                }
            }
            p = PeriodoNomina.de(p.inicio().minusDays(1), ini0, dias);
        }
        return total;
    }

    // --- Internos ---

    /** Año de arranque del portal; nada anterior tiene datos. Acota el parámetro público. */
    private static final int ANIO_MIN = 2000;

    /**
     * Normaliza el parámetro {@code anio} recibido del cliente a un rango sensato
     * [{@value #ANIO_MIN}, anioActual]. Un valor nulo o fuera de rango se trata como el
     * año en curso. Evita que un valor arbitrario (p. ej. {@code anio=999999999})
     * dispare un bucle gigante en {@link #aniosDisponibles} o una fecha inválida.
     * Compartido por la analítica personal ("Mis estadísticas").
     */
    static int anioValido(Integer anioParam, int anioActual) {
        if (anioParam == null || anioParam < ANIO_MIN || anioParam > anioActual) {
            return anioActual;
        }
        return anioParam;
    }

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

    /** Porcentaje con dos decimales, p. ej. "12.34%". */
    private static String pctTexto(long parte, long total) {
        double v = total > 0 ? parte * 100.0 / total : 0.0;
        return String.format(Locale.US, "%.2f%%", v);
    }

    private static String moneda(long centavos, String moneda) {
        return "$" + String.format(Locale.US, "%,.2f", centavos / 100.0) + " " + moneda;
    }
}
