package com.agentesocial.portalrdp.servicio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.CierrePeriodo;
import com.agentesocial.portalrdp.dominio.CierrePeriodoPago;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.RegistroTiempo;
import com.agentesocial.portalrdp.dominio.TarifaEmpleado;
import com.agentesocial.portalrdp.dominio.TipoTarifa;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.CierrePeriodoPagoRepository;
import com.agentesocial.portalrdp.repositorio.CierrePeriodoRepository;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.MovimientoVacacionesRepository;
import com.agentesocial.portalrdp.repositorio.RegistroTiempoRepository;
import com.agentesocial.portalrdp.repositorio.TarifaEmpleadoRepository;

/**
 * Nómina (fase E): periodos de pago de duración fija, cálculo del pago por empleado
 * (por hora o quincenal fija) y cierre inmutable del periodo con el detalle congelado.
 */
@Service
public class NominaService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final EmpleadoRepository empleadoRepository;
    private final RegistroTiempoRepository registroRepository;
    private final MovimientoVacacionesRepository movimientoRepository;
    private final TarifaEmpleadoRepository tarifaRepository;
    private final CierrePeriodoRepository cierreRepository;
    private final CierrePeriodoPagoRepository pagoRepository;
    private final AuditoriaService auditoriaService;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public NominaService(EmpleadoRepository empleadoRepository,
                         RegistroTiempoRepository registroRepository,
                         MovimientoVacacionesRepository movimientoRepository,
                         TarifaEmpleadoRepository tarifaRepository,
                         CierrePeriodoRepository cierreRepository,
                         CierrePeriodoPagoRepository pagoRepository,
                         AuditoriaService auditoriaService,
                         PropiedadesAsistencia propiedades,
                         Clock reloj) {
        this.empleadoRepository = empleadoRepository;
        this.registroRepository = registroRepository;
        this.movimientoRepository = movimientoRepository;
        this.tarifaRepository = tarifaRepository;
        this.cierreRepository = cierreRepository;
        this.pagoRepository = pagoRepository;
        this.auditoriaService = auditoriaService;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    /** Periodo de nómina que contiene a esa fecha. */
    public PeriodoNomina periodoDe(LocalDate fecha) {
        return PeriodoNomina.de(fecha, propiedades.getPeriodoInicio(), propiedades.getPeriodoDias());
    }

    @Transactional(readOnly = true)
    public NominaVista calcular(LocalDate fecha) {
        return calcular(fecha, null);
    }

    /** Nómina del periodo, opcionalmente filtrada a un departamento (null = todos). */
    public NominaVista calcular(LocalDate fecha, Long departamentoId) {
        PeriodoNomina periodo = periodoDe(fecha);
        String moneda = propiedades.getMonedaPorDefecto();
        ZoneId zona = ZoneId.of(propiedades.getZonaHorariaPorDefecto());
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), zona);

        CierrePeriodo cierre = cierreRepository.findByPeriodoInicio(periodo.inicio()).orElse(null);
        boolean cerrado = cierre != null;
        long jornadasAbiertas = registroRepository
                .countByFechaLaboralBetweenAndSalidaEnIsNullAndAnuladoEnIsNull(periodo.inicio(), periodo.fin());

        Map<Long, Long> snapshot = new HashMap<>();
        if (cerrado) {
            for (CierrePeriodoPago p : pagoRepository.findByCierre_Id(cierre.getId())) {
                snapshot.put(p.getEmpleado().getId(), p.getMontoCentavos());
            }
        }

        List<CalculoFila> calculo = calcularFilas(periodo);
        List<FilaNominaVista> filas = new ArrayList<>();
        long totalPago = 0;
        long totalCent = 0;
        for (CalculoFila c : calculo) {
            var depto = c.empleado.getUsuario().getDepartamento();
            Long deptoId = depto != null ? depto.getId() : null;
            // Filtro por departamento (null = todos).
            if (departamentoId != null && !departamentoId.equals(deptoId)) {
                continue;
            }
            long pago = cerrado ? snapshot.getOrDefault(c.empleado.getId(), 0L) : c.pagoCentavos;
            // En periodos cerrados solo se muestran empleados con pago congelado o con actividad.
            if (cerrado && pago == 0 && c.centesimas == 0) {
                continue;
            }
            totalPago += pago;
            totalCent += c.centesimas;
            filas.add(new FilaNominaVista(
                    c.empleado.getId(),
                    c.empleado.getUsuario().getNombre(),
                    deptoId,
                    depto != null ? depto.getNombre() : "—",
                    Horas.texto(c.centesimas),
                    c.tarifa != null ? c.tarifa.getTipo().etiqueta() : "—",
                    c.tarifa != null ? moneda(c.tarifa.getMontoCentavos(), moneda) : "Sin tarifa",
                    moneda(pago, moneda),
                    c.dias,
                    c.tarifa == null));
        }

        boolean puedeCerrar = !cerrado && hoy.isAfter(periodo.fin()) && jornadasAbiertas == 0;
        return new NominaVista(
                FECHA.format(periodo.inicio()) + " – " + FECHA.format(periodo.fin()),
                periodo.inicio().toString(),
                periodo.inicio().minusDays(propiedades.getPeriodoDias()).toString(),
                periodo.inicio().plusDays(propiedades.getPeriodoDias()).toString(),
                cerrado,
                cerrado ? FECHA_HORA.format(cierre.getCerradoEn().atZone(zona)) : null,
                puedeCerrar,
                jornadasAbiertas,
                Horas.texto(totalCent),
                moneda(totalPago, moneda),
                moneda,
                filas);
    }

    /**
     * Lo generado (bruto) por un empleado en el periodo que contiene a {@code fecha},
     * dado el total de horas en centésimas. Si el periodo está cerrado usa el monto
     * congelado; si está abierto lo estima con la tarifa vigente. Devuelve el texto en
     * null cuando no hay tarifa aplicable y el periodo sigue abierto (no se muestra dinero).
     */
    @Transactional(readOnly = true)
    public EstimadoPeriodo estimadoEmpleado(Long empleadoId, LocalDate fecha, long centesimasTrabajadas) {
        PeriodoNomina periodo = periodoDe(fecha);
        String moneda = propiedades.getMonedaPorDefecto();
        CierrePeriodo cierre = cierreRepository.findByPeriodoInicio(periodo.inicio()).orElse(null);
        if (cierre != null) {
            long monto = pagoRepository.findByCierre_IdAndEmpleado_Id(cierre.getId(), empleadoId)
                    .map(CierrePeriodoPago::getMontoCentavos).orElse(0L);
            return new EstimadoPeriodo(moneda(monto, moneda), true);
        }
        TarifaEmpleado tarifa = tarifaRepository
                .findTopByEmpleado_IdAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(empleadoId, periodo.fin())
                .orElse(null);
        if (tarifa == null) {
            return new EstimadoPeriodo(null, false);
        }
        return new EstimadoPeriodo(moneda(pago(tarifa, centesimasTrabajadas), moneda), false);
    }

    @Transactional
    public void cerrar(LocalDate fecha, Long actorId, String actorCorreo) {
        PeriodoNomina periodo = periodoDe(fecha);
        if (cierreRepository.findByPeriodoInicio(periodo.inicio()).isPresent()) {
            throw new ReglaNegocioException("El periodo ya está cerrado.");
        }
        ZoneId zona = ZoneId.of(propiedades.getZonaHorariaPorDefecto());
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), zona);
        if (!hoy.isAfter(periodo.fin())) {
            throw new ReglaNegocioException("No puedes cerrar un periodo que aún no termina.");
        }
        if (registroRepository.countByFechaLaboralBetweenAndSalidaEnIsNullAndAnuladoEnIsNull(
                periodo.inicio(), periodo.fin()) > 0) {
            throw new ReglaNegocioException("Hay jornadas abiertas en el periodo. Ciérralas antes.");
        }

        String moneda = propiedades.getMonedaPorDefecto();
        List<CalculoFila> calculo = calcularFilas(periodo);
        // total_minutos del cierre: equivalente en minutos de las centésimas (registro histórico).
        long totalCent = calculo.stream().mapToLong(c -> c.centesimas).sum();
        int totalMinutos = (int) Math.round(totalCent * 0.6);
        long totalPago = 0;

        CierrePeriodo cierre = cierreRepository.save(
                new CierrePeriodo(periodo.inicio(), periodo.fin(), totalMinutos, moneda, actorId));
        for (CalculoFila c : calculo) {
            if (c.pagoCentavos > 0) {
                pagoRepository.save(new CierrePeriodoPago(cierre, c.empleado, c.pagoCentavos));
                totalPago += c.pagoCentavos;
            }
        }
        auditoriaService.nominaPeriodoCerrado(actorId, actorCorreo,
                "Periodo " + FECHA.format(periodo.inicio()) + "–" + FECHA.format(periodo.fin())
                        + " cerrado. Total: " + moneda(totalPago, moneda));
    }

    // --- Tarifas ---

    @Transactional(readOnly = true)
    public TarifasEmpleadoVista tarifas(Long empleadoId) {
        Empleado empleado = empleadoRepository.findById(empleadoId)
                .orElseThrow(() -> new ReglaNegocioException("Empleado no encontrado."));
        String moneda = propiedades.getMonedaPorDefecto();
        List<TarifaVista> tarifas = tarifaRepository.findByEmpleado_IdOrderByVigenteDesdeDesc(empleadoId).stream()
                .map(t -> new TarifaVista(t.getId(), t.getTipo().etiqueta(),
                        moneda(t.getMontoCentavos(), moneda), FECHA.format(t.getVigenteDesde())))
                .toList();
        return new TarifasEmpleadoVista(empleadoId, empleado.getUsuario().getNombre(), moneda, tarifas);
    }

    /** Lista de empleados con su tarifa vigente actual, para el acceso directo a tarifas. */
    @Transactional(readOnly = true)
    public List<TarifaRosterVista> rosterTarifas() {
        String moneda = propiedades.getMonedaPorDefecto();
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), ZoneId.of(propiedades.getZonaHorariaPorDefecto()));
        List<TarifaRosterVista> filas = new ArrayList<>();
        for (Empleado e : empleadoRepository.listarConUsuario()) {
            TarifaEmpleado t = tarifaRepository
                    .findTopByEmpleado_IdAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(e.getId(), hoy)
                    .orElse(null);
            String depto = e.getUsuario().getDepartamento() != null
                    ? e.getUsuario().getDepartamento().getNombre() : "—";
            String texto = t == null ? "Sin tarifa"
                    : moneda(t.getMontoCentavos(), moneda) + (t.getTipo() == TipoTarifa.HORA ? "/h" : " quincenal");
            filas.add(new TarifaRosterVista(e.getId(), e.getUsuario().getNombre(), depto, texto, t == null));
        }
        return filas;
    }

    @Transactional
    public void agregarTarifa(Long empleadoId, TipoTarifa tipo, String monto, LocalDate vigenteDesde, Long actorId) {
        Empleado empleado = empleadoRepository.findById(empleadoId)
                .orElseThrow(() -> new ReglaNegocioException("Empleado no encontrado."));
        if (tipo == null) {
            throw new ReglaNegocioException("El tipo de tarifa es obligatorio.");
        }
        if (vigenteDesde == null) {
            throw new ReglaNegocioException("La fecha de vigencia es obligatoria.");
        }
        long centavos = parseMonto(monto);
        tarifaRepository.save(new TarifaEmpleado(empleado, tipo, centavos, vigenteDesde, actorId));
    }

    @Transactional
    public void eliminarTarifa(Long tarifaId) {
        if (!tarifaRepository.existsById(tarifaId)) {
            throw new ReglaNegocioException("Tarifa no encontrada.");
        }
        tarifaRepository.deleteById(tarifaId);
    }

    @Transactional(readOnly = true)
    public String exportarCsv(LocalDate fecha) {
        return exportarCsv(fecha, null);
    }

    @Transactional(readOnly = true)
    public String exportarCsv(LocalDate fecha, Long departamentoId) {
        NominaVista v = calcular(fecha, departamentoId);
        StringBuilder sb = new StringBuilder("Empleado,Departamento,Horas,Tipo,Tarifa,Dias,Pago (" + v.moneda() + ")\n");
        for (FilaNominaVista f : v.filas()) {
            sb.append(csv(f.nombre())).append(',').append(csv(f.departamento())).append(',')
                    .append(csv(f.horasTexto())).append(',')
                    .append(csv(f.tipoTarifaTexto())).append(',').append(csv(f.tarifaTexto())).append(',')
                    .append(f.dias()).append(',').append(csv(f.pagoTexto())).append('\n');
        }
        return sb.toString();
    }

    /**
     * Costo y horas por empleado en un periodo (trabajado + vacaciones pagadas),
     * para la analítica. Reutiliza el mismo cálculo que la nómina, así los números
     * cuadran con lo que se paga.
     */
    @Transactional(readOnly = true)
    public List<CostoEmpleadoPeriodo> costosDePeriodo(PeriodoNomina periodo) {
        List<CostoEmpleadoPeriodo> out = new ArrayList<>();
        for (CalculoFila c : calcularFilas(periodo)) {
            out.add(new CostoEmpleadoPeriodo(c.empleado().getId(), c.centesimas(), c.pagoCentavos()));
        }
        return out;
    }

    // --- Internos ---

    private List<CalculoFila> calcularFilas(PeriodoNomina periodo) {
        // Cada jornada se redondea a CENTÉSIMAS de hora y se suman: así cuadra con el
        // timesheet (donde los renglones del día suman el total del día y del periodo).
        Map<Long, Long> centesimas = new HashMap<>();
        Map<Long, Set<LocalDate>> dias = new HashMap<>();
        for (RegistroTiempo r : registroRepository
                .findByFechaLaboralBetweenAndSalidaEnIsNotNullAndAnuladoEnIsNull(periodo.inicio(), periodo.fin())) {
            long empId = r.getEmpleado().getId();
            centesimas.merge(empId, Horas.centesimas(Duration.between(r.getEntradaEn(), r.getSalidaEn())), Long::sum);
            dias.computeIfAbsent(empId, k -> new HashSet<>()).add(r.getFechaLaboral());
        }
        // Vacaciones pagadas del periodo: se suman a las horas a pagar (a la tarifa del empleado).
        Map<Long, Long> vacaciones = new HashMap<>();
        for (Object[] fila : movimientoRepository.vacacionCentesimasPorEmpleado(periodo.inicio(), periodo.fin())) {
            vacaciones.put((Long) fila[0], ((Number) fila[1]).longValue());
        }
        List<CalculoFila> filas = new ArrayList<>();
        for (Empleado e : empleadoRepository.listarConUsuario()) {
            long trabajado = centesimas.getOrDefault(e.getId(), 0L);
            long vac = vacaciones.getOrDefault(e.getId(), 0L);
            long cent = trabajado + vac; // horas pagadas = trabajado + vacaciones
            int d = dias.getOrDefault(e.getId(), Set.of()).size();
            TarifaEmpleado tarifa = tarifaRepository
                    .findTopByEmpleado_IdAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(e.getId(), periodo.fin())
                    .orElse(null);
            long pago = pago(tarifa, cent);
            filas.add(new CalculoFila(e, cent, d, tarifa, pago));
        }
        return filas;
    }

    /** Pago en centavos: por hora = centésimas/100 * tarifa; quincenal = cantidad fija. */
    private static long pago(TarifaEmpleado tarifa, long centesimas) {
        if (tarifa == null) {
            return 0;
        }
        return switch (tarifa.getTipo()) {
            case HORA -> Math.round(centesimas / 100.0 * tarifa.getMontoCentavos());
            case QUINCENA -> tarifa.getMontoCentavos();
        };
    }

    private long parseMonto(String monto) {
        if (monto == null || monto.isBlank()) {
            throw new ReglaNegocioException("El monto es obligatorio.");
        }
        try {
            long centavos = new BigDecimal(monto.strip())
                    .movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
            if (centavos <= 0) {
                throw new ReglaNegocioException("El monto debe ser mayor que cero.");
            }
            return centavos;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new ReglaNegocioException("Monto no válido.");
        }
    }

    private static String moneda(long centavos, String moneda) {
        return "$" + String.format(Locale.US, "%,.2f", centavos / 100.0) + " " + moneda;
    }

    private static String csv(String valor) {
        String v = valor == null ? "" : neutralizarFormula(valor);
        v = v.replace("\"", "\"\"");
        return "\"" + v + "\"";
    }

    /**
     * Evita la inyección de fórmulas (CSV injection): una celda que empieza por
     * {@code = + - @} (o tab/CR) la evalúa Excel/Sheets como fórmula aunque vaya
     * entrecomillada. Se antepone un apóstrofo para que se trate como texto.
     */
    static String neutralizarFormula(String valor) {
        if (!valor.isEmpty() && "=+-@\t\r".indexOf(valor.charAt(0)) >= 0) {
            return "'" + valor;
        }
        return valor;
    }

    /** Cálculo intermedio por empleado dentro de un periodo (horas en centésimas). */
    private record CalculoFila(Empleado empleado, long centesimas, int dias, TarifaEmpleado tarifa, long pagoCentavos) {
    }
}
