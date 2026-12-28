package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.MovimientoVacaciones;
import com.agentesocial.portalrdp.dominio.OrigenRegistro;
import com.agentesocial.portalrdp.dominio.RegistroTiempo;
import com.agentesocial.portalrdp.dominio.TipoMovimientoVacaciones;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.MovimientoVacacionesRepository;
import com.agentesocial.portalrdp.repositorio.RegistroTiempoRepository;

/**
 * Asistencia del empleado: fichar entrada/salida, estado y su historial de horas
 * por periodo de dos semanas (agrupado por día). Las horas se expresan en centésimas
 * de hora y se suman: así los renglones suman el total del día y los días el del periodo.
 */
@Service
public class AsistenciaService {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Locale ES = new Locale("es");

    private final EmpleadoService empleadoService;
    private final RegistroTiempoRepository registroRepository;
    private final MovimientoVacacionesRepository movimientoRepository;
    private final NominaService nominaService;
    private final RecompensaService recompensaService;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public AsistenciaService(EmpleadoService empleadoService,
                             RegistroTiempoRepository registroRepository,
                             MovimientoVacacionesRepository movimientoRepository,
                             NominaService nominaService,
                             RecompensaService recompensaService,
                             PropiedadesAsistencia propiedades,
                             Clock reloj) {
        this.empleadoService = empleadoService;
        this.registroRepository = registroRepository;
        this.movimientoRepository = movimientoRepository;
        this.nominaService = nominaService;
        this.recompensaService = recompensaService;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    /** Ficha la entrada. Rechaza si ya hay una jornada abierta. */
    @Transactional
    public void entrar(Long usuarioId) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        if (!empleado.isActivo()) {
            throw new ReglaNegocioException("Tu perfil de empleado está inactivo. Contacta al administrador.");
        }
        registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(empleado.getId()).ifPresent(r -> {
            throw new ReglaNegocioException("Ya tienes una jornada abierta. Ficha la salida primero.");
        });
        Instant ahora = reloj.instant();
        LocalDate fechaLaboral = LocalDate.ofInstant(ahora, zonaDe(empleado));
        registroRepository.save(new RegistroTiempo(empleado, ahora, fechaLaboral, OrigenRegistro.EMPLEADO));
    }

    /** Ficha la salida de la jornada abierta. Rechaza si no hay ninguna. */
    @Transactional
    public void salir(Long usuarioId) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        RegistroTiempo abierto = registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(empleado.getId())
                .orElseThrow(() -> new ReglaNegocioException("No tienes una jornada abierta."));
        abierto.setSalidaEn(reloj.instant());
        registroRepository.save(abierto);
        // Al cerrar la jornada, actualiza la acumulacion de recompensas (idempotente).
        recompensaService.recalcular(empleado);
    }

    /** Estado actual (tarjeta de fichaje + jornadas de hoy). Provisiona el empleado si hace falta. */
    @Transactional
    public EstadoFichajeVista estado(Long usuarioId) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        ZoneId zona = zonaDe(empleado);
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), zona);

        RegistroTiempo abierto = registroRepository
                .findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(empleado.getId()).orElse(null);

        long totalHoyCent = 0;
        List<RegistroTiempoVista> hoyVista = new ArrayList<>();
        for (RegistroTiempo r : registroRepository
                .findByEmpleado_IdAndFechaLaboralOrderByEntradaEnAsc(empleado.getId(), hoy)) {
            if (r.estaAnulado()) {
                continue;
            }
            if (!r.estaAbierto()) {
                totalHoyCent += Horas.centesimas(duracionCerrada(r));
            }
            hoyVista.add(mapVista(r, zona));
        }

        boolean fichado = abierto != null;
        String horaEntrada = fichado ? HORA.format(abierto.getEntradaEn().atZone(zona)) : null;
        return new EstadoFichajeVista(fichado, horaEntrada, Horas.texto(totalHoyCent), hoyVista);
    }

    /**
     * Historial de horas del periodo que contiene a {@code fecha} (o el actual si es null),
     * agrupado por día con subtotal por día. Las jornadas abiertas no suman.
     */
    @Transactional
    public TimesheetVista timesheet(Long usuarioId, LocalDate fecha) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        ZoneId zona = zonaDe(empleado);
        LocalDate base = fecha != null ? fecha : LocalDate.ofInstant(reloj.instant(), zona);
        PeriodoNomina periodo = PeriodoNomina.de(base, propiedades.getPeriodoInicio(), propiedades.getPeriodoDias());

        // Agrupar jornadas por día (más recientes primero); dentro del día, cronológico.
        Map<LocalDate, List<RegistroTiempo>> porDia = new TreeMap<>(Comparator.reverseOrder());
        for (RegistroTiempo r : registroRepository
                .findByEmpleado_IdAndFechaLaboralBetweenAndAnuladoEnIsNullOrderByEntradaEnAsc(
                        empleado.getId(), periodo.inicio(), periodo.fin())) {
            porDia.computeIfAbsent(r.getFechaLaboral(), k -> new ArrayList<>()).add(r);
        }

        // Vacaciones (canjes vigentes) imputadas a días del periodo: líneas aparte.
        Map<LocalDate, List<MovimientoVacaciones>> vacPorDia = new TreeMap<>(Comparator.reverseOrder());
        for (MovimientoVacaciones m : movimientoRepository
                .findByEmpleado_IdAndTipoAndAnuladoEnIsNullAndFechaVacacionBetweenOrderByFechaVacacionAsc(
                        empleado.getId(), TipoMovimientoVacaciones.CANJE, periodo.inicio(), periodo.fin())) {
            vacPorDia.computeIfAbsent(m.getFechaVacacion(), k -> new ArrayList<>()).add(m);
        }

        // Unión de días (con jornadas y/o con vacaciones), más recientes primero.
        Set<LocalDate> fechas = new TreeSet<>(Comparator.reverseOrder());
        fechas.addAll(porDia.keySet());
        fechas.addAll(vacPorDia.keySet());

        long periodoCent = 0;      // horas trabajadas del periodo
        long periodoVacCent = 0;   // horas de vacaciones (pagadas) del periodo
        List<DiaTimesheetVista> dias = new ArrayList<>();
        for (LocalDate fechaDia : fechas) {
            long diaCent = 0;
            List<PunchVista> punches = new ArrayList<>();
            for (RegistroTiempo r : porDia.getOrDefault(fechaDia, List.of())) {
                boolean abierto = r.estaAbierto();
                long c = abierto ? 0 : Horas.centesimas(duracionCerrada(r));
                diaCent += c;
                punches.add(new PunchVista(
                        HORA.format(r.getEntradaEn().atZone(zona)),
                        abierto ? "—" : HORA.format(r.getSalidaEn().atZone(zona)),
                        abierto ? "—" : Horas.texto(c),
                        abierto));
            }
            List<VacacionTimesheetVista> vacaciones = new ArrayList<>();
            for (MovimientoVacaciones m : vacPorDia.getOrDefault(fechaDia, List.of())) {
                long vc = Math.abs(m.getCentesimas());
                periodoVacCent += vc;
                vacaciones.add(new VacacionTimesheetVista(Horas.texto(vc), m.getNota()));
            }
            periodoCent += diaCent;
            dias.add(new DiaTimesheetVista(diaSemana(fechaDia), FECHA.format(fechaDia),
                    Horas.texto(diaCent), punches, vacaciones));
        }

        // El generado se calcula sobre trabajado + vacaciones (vacaciones pagadas).
        long totalGeneralCent = periodoCent + periodoVacCent;
        EstimadoPeriodo estimado = nominaService.estimadoEmpleado(empleado.getId(), base, totalGeneralCent);

        int dd = propiedades.getPeriodoDias();
        return new TimesheetVista(
                FECHA.format(periodo.inicio()) + " – " + FECHA.format(periodo.fin()),
                periodo.inicio().minusDays(dd).toString(),
                periodo.inicio().plusDays(dd).toString(),
                Horas.texto(periodoCent),
                Horas.texto(periodoVacCent),
                Horas.texto(totalGeneralCent),
                periodoVacCent > 0,
                estimado.generadoTexto(),
                estimado.cerrado(),
                dias);
    }

    // --- internos ---

    private ZoneId zonaDe(Empleado empleado) {
        return ZoneId.of(empleado.getZonaHoraria());
    }

    private Duration duracionCerrada(RegistroTiempo r) {
        return Duration.between(r.getEntradaEn(), r.getSalidaEn());
    }

    private RegistroTiempoVista mapVista(RegistroTiempo r, ZoneId zona) {
        boolean abierto = r.estaAbierto();
        String salida = abierto ? "—" : HORA.format(r.getSalidaEn().atZone(zona));
        String horasTexto = abierto ? "—" : Horas.texto(Horas.centesimas(duracionCerrada(r)));
        return new RegistroTiempoVista(
                r.getId(),
                FECHA.format(r.getFechaLaboral()),
                HORA.format(r.getEntradaEn().atZone(zona)),
                salida,
                horasTexto,
                abierto,
                r.getOrigen().etiqueta());
    }

    private static String diaSemana(LocalDate fecha) {
        String d = fecha.getDayOfWeek().getDisplayName(TextStyle.FULL, ES);
        return d.substring(0, 1).toUpperCase(ES) + d.substring(1);
    }
}
