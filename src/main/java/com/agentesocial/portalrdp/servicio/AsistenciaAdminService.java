package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.CorreccionRegistro;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.OrigenRegistro;
import com.agentesocial.portalrdp.dominio.RegistroTiempo;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.CorreccionRegistroRepository;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.RegistroTiempoRepository;

import jakarta.persistence.criteria.Predicate;

/**
 * Administracion de asistencia (fase B): resumen del dia, quien trabaja ahora,
 * roster de empleados y las acciones del admin (fichar por un empleado, registro
 * manual, correccion y anulacion). Toda accion que modifica datos queda auditada.
 */
@Service
public class AsistenciaAdminService {

    public static final int TAMANO_PAGINA = 25;

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private final EmpleadoRepository empleadoRepository;
    private final RegistroTiempoRepository registroRepository;
    private final CorreccionRegistroRepository correccionRepository;
    private final AuditoriaService auditoriaService;
    private final RecompensaService recompensaService;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public AsistenciaAdminService(EmpleadoRepository empleadoRepository,
                                  RegistroTiempoRepository registroRepository,
                                  CorreccionRegistroRepository correccionRepository,
                                  AuditoriaService auditoriaService,
                                  RecompensaService recompensaService,
                                  PropiedadesAsistencia propiedades,
                                  Clock reloj) {
        this.empleadoRepository = empleadoRepository;
        this.registroRepository = registroRepository;
        this.correccionRepository = correccionRepository;
        this.auditoriaService = auditoriaService;
        this.recompensaService = recompensaService;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    // --- Lecturas ---

    @Transactional(readOnly = true)
    public ResumenAsistenciaVista resumen() {
        int empleados = (int) empleadoRepository.count();
        int fichadosAhora = registroRepository.findBySalidaEnIsNullAndAnuladoEnIsNullOrderByEntradaEnAsc().size();
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), zonaPorDefecto());
        List<RegistroTiempo> deHoy = registroRepository.findByFechaLaboralAndAnuladoEnIsNull(hoy);
        long totalCent = 0;
        for (RegistroTiempo r : deHoy) {
            if (!r.estaAbierto()) {
                totalCent += Horas.centesimas(Duration.between(r.getEntradaEn(), r.getSalidaEn()));
            }
        }
        return new ResumenAsistenciaVista(empleados, fichadosAhora, deHoy.size(), Horas.texto(totalCent));
    }

    @Transactional(readOnly = true)
    public List<EnVivoFilaVista> enVivo() {
        List<EnVivoFilaVista> filas = new ArrayList<>();
        for (RegistroTiempo r : registroRepository.findBySalidaEnIsNullAndAnuladoEnIsNullOrderByEntradaEnAsc()) {
            Empleado e = r.getEmpleado();
            ZoneId zona = zonaDe(e);
            filas.add(new EnVivoFilaVista(
                    e.getId(),
                    e.getUsuario().getNombre(),
                    departamentoDe(e),
                    FECHA.format(r.getFechaLaboral()),
                    HORA.format(r.getEntradaEn().atZone(zona))));
        }
        return filas;
    }

    @Transactional(readOnly = true)
    public List<RosterFilaVista> roster() {
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), zonaPorDefecto());
        // Jornada abierta por empleado (estado "trabajando" + desde qué hora).
        Map<Long, Instant> entradaAbierta = new HashMap<>();
        for (RegistroTiempo r : registroRepository.findBySalidaEnIsNullAndAnuladoEnIsNullOrderByEntradaEnAsc()) {
            entradaAbierta.putIfAbsent(r.getEmpleado().getId(), r.getEntradaEn());
        }
        // Horas trabajadas hoy por empleado (solo jornadas cerradas de hoy).
        Map<Long, Long> horasHoy = new HashMap<>();
        for (RegistroTiempo r : registroRepository.findByFechaLaboralAndAnuladoEnIsNull(hoy)) {
            if (!r.estaAbierto()) {
                horasHoy.merge(r.getEmpleado().getId(),
                        Horas.centesimas(Duration.between(r.getEntradaEn(), r.getSalidaEn())), Long::sum);
            }
        }
        Map<Long, Instant> ultimas = new HashMap<>();
        for (Object[] fila : registroRepository.ultimaEntradaPorEmpleado()) {
            ultimas.put((Long) fila[0], (Instant) fila[1]);
        }
        List<RosterFilaVista> filas = new ArrayList<>();
        for (Empleado e : empleadoRepository.listarConUsuario()) {
            ZoneId zona = zonaDe(e);
            Instant abierta = entradaAbierta.get(e.getId());
            Instant ultima = ultimas.get(e.getId());
            filas.add(new RosterFilaVista(
                    e.getId(),
                    e.getUsuario().getNombre(),
                    departamentoDe(e),
                    abierta != null,
                    abierta != null ? HORA.format(abierta.atZone(zona)) : null,
                    Horas.texto(horasHoy.getOrDefault(e.getId(), 0L)),
                    ultima != null ? FECHA_HORA.format(ultima.atZone(zona)) : "—"));
        }
        return filas;
    }

    /** Gestión de asistencia de un empleado: estado, periodo navegable y jornadas por día. */
    @Transactional(readOnly = true)
    public EmpleadoAsistenciaVista empleadoAsistencia(Long empleadoId, LocalDate fecha) {
        Empleado empleado = cargarEmpleado(empleadoId);
        ZoneId zona = zonaDe(empleado);
        LocalDate base = fecha != null ? fecha : LocalDate.ofInstant(reloj.instant(), zona);
        PeriodoNomina periodo = PeriodoNomina.de(base, propiedades.getPeriodoInicio(), propiedades.getPeriodoDias());

        RegistroTiempo abierta = registroRepository
                .findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(empleadoId).orElse(null);

        // Jornadas del periodo (incluye anuladas para poder gestionarlas), por día (más reciente primero).
        FiltroRegistros filtro = new FiltroRegistros(empleadoId, periodo.inicio(), periodo.fin());
        Map<LocalDate, List<RegistroTiempo>> porDia = new TreeMap<>(Comparator.reverseOrder());
        for (RegistroTiempo r : registroRepository.findAll(spec(filtro), Sort.by(Sort.Direction.ASC, "entradaEn"))) {
            porDia.computeIfAbsent(r.getFechaLaboral(), k -> new ArrayList<>()).add(r);
        }
        long totalCent = 0;
        List<EmpleadoAsistenciaVista.DiaAsistenciaAdminVista> dias = new ArrayList<>();
        for (Map.Entry<LocalDate, List<RegistroTiempo>> ent : porDia.entrySet()) {
            long diaCent = 0;
            List<RegistroAdminVista> jornadas = new ArrayList<>();
            for (RegistroTiempo r : ent.getValue()) {
                if (!r.estaAbierto() && !r.estaAnulado()) {
                    diaCent += Horas.centesimas(Duration.between(r.getEntradaEn(), r.getSalidaEn()));
                }
                jornadas.add(mapAdmin(r, 0));
            }
            totalCent += diaCent;
            dias.add(new EmpleadoAsistenciaVista.DiaAsistenciaAdminVista(
                    diaSemana(ent.getKey()), FECHA.format(ent.getKey()), Horas.texto(diaCent), jornadas));
        }

        return new EmpleadoAsistenciaVista(
                empleadoId,
                empleado.getUsuario().getNombre(),
                departamentoDe(empleado),
                abierta != null,
                abierta != null ? HORA.format(abierta.getEntradaEn().atZone(zona)) : null,
                FECHA.format(periodo.inicio()) + " – " + FECHA.format(periodo.fin()),
                periodo.inicio().minusDays(1).toString(),
                periodo.fin().plusDays(1).toString(),
                periodo.inicio().toString(),
                Horas.texto(totalCent),
                dias);
    }

    private static String diaSemana(LocalDate fecha) {
        String d = fecha.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.of("es"));
        return d.substring(0, 1).toUpperCase(Locale.of("es")) + d.substring(1);
    }

    @Transactional(readOnly = true)
    public ResultadoRegistros listar(FiltroRegistros filtro, int pagina) {
        int p = Math.max(pagina, 0);
        Pageable pageable = PageRequest.of(p, TAMANO_PAGINA, Sort.by(Sort.Direction.DESC, "entradaEn"));
        Page<RegistroTiempo> page = registroRepository.findAll(spec(filtro), pageable);

        List<Long> ids = page.getContent().stream().map(RegistroTiempo::getId).toList();
        Map<Long, Integer> correcciones = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] fila : correccionRepository.contarPorRegistro(ids)) {
                correcciones.put((Long) fila[0], ((Number) fila[1]).intValue());
            }
        }
        List<RegistroAdminVista> filas = new ArrayList<>();
        for (RegistroTiempo r : page.getContent()) {
            filas.add(mapAdmin(r, correcciones.getOrDefault(r.getId(), 0)));
        }
        return new ResultadoRegistros(filas, p, page.getTotalPages(), page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public RegistroDetalleVista detalle(Long registroId) {
        RegistroTiempo r = cargar(registroId);
        ZoneId zona = zonaDe(r.getEmpleado());
        List<CorreccionVista> correcciones = new ArrayList<>();
        for (CorreccionRegistro c : correccionRepository.findByRegistro_IdOrderByCreadoEnDesc(registroId)) {
            correcciones.add(new CorreccionVista(
                    FECHA_HORA.format(c.getCreadoEn().atZone(zona)),
                    rango(c.getEntradaAnterior(), c.getSalidaAnterior(), zona),
                    rango(c.getEntradaNueva(), c.getSalidaNueva(), zona),
                    c.getMotivo()));
        }
        String entradaInput = INPUT.format(r.getEntradaEn().atZone(zona));
        String salidaInput = r.getSalidaEn() != null ? INPUT.format(r.getSalidaEn().atZone(zona)) : "";
        return new RegistroDetalleVista(mapAdmin(r, correcciones.size()),
                correcciones, r.getMotivoAnulacion(), entradaInput, salidaInput);
    }

    // --- Acciones ---

    @Transactional
    public void ficharEntradaEmpleado(Long empleadoId, Long actorId, String actorCorreo) {
        Empleado empleado = cargarEmpleado(empleadoId);
        registroRepository.findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(empleadoId).ifPresent(r -> {
            throw new ReglaNegocioException("El empleado ya tiene una jornada abierta.");
        });
        Instant ahora = reloj.instant();
        LocalDate fechaLaboral = LocalDate.ofInstant(ahora, zonaDe(empleado));
        registroRepository.save(new RegistroTiempo(empleado, ahora, fechaLaboral, OrigenRegistro.ADMIN));
        auditoriaService.asistenciaFichajeAdmin(actorId, actorCorreo, empleado.getUsuario().getId(),
                "Entrada registrada por el administrador");
    }

    @Transactional
    public void ficharSalidaEmpleado(Long empleadoId, Long actorId, String actorCorreo) {
        Empleado empleado = cargarEmpleado(empleadoId);
        RegistroTiempo abierto = registroRepository
                .findFirstByEmpleado_IdAndSalidaEnIsNullAndAnuladoEnIsNull(empleadoId)
                .orElseThrow(() -> new ReglaNegocioException("El empleado no tiene una jornada abierta."));
        abierto.setSalidaEn(reloj.instant());
        registroRepository.save(abierto);
        // Al cerrar la jornada se materializan las horas trabajadas: recalcula recompensas
        // (como registroManual/corregir/anular), para no dejar la acumulación desfasada.
        recompensaService.recalcular(empleado);
        auditoriaService.asistenciaFichajeAdmin(actorId, actorCorreo, empleado.getUsuario().getId(),
                "Salida registrada por el administrador");
    }

    @Transactional
    public void registroManual(Long empleadoId, String entradaLocal, String salidaLocal, String motivo,
                               Long actorId, String actorCorreo) {
        Empleado empleado = cargarEmpleado(empleadoId);
        ZoneId zona = zonaDe(empleado);
        Instant entrada = requerir(parse(entradaLocal, zona), "La entrada es obligatoria.");
        Instant salida = requerir(parse(salidaLocal, zona), "La salida es obligatoria.");
        if (!salida.isAfter(entrada)) {
            throw new ReglaNegocioException("La salida debe ser posterior a la entrada.");
        }
        exigirMotivo(motivo);
        LocalDate fechaLaboral = LocalDate.ofInstant(entrada, zona);
        RegistroTiempo r = new RegistroTiempo(empleado, entrada, fechaLaboral, OrigenRegistro.ADMIN);
        r.setSalidaEn(salida);
        registroRepository.save(r);
        recompensaService.recalcular(empleado);
        auditoriaService.asistenciaRegistroManual(actorId, actorCorreo, empleado.getUsuario().getId(),
                "Registro manual " + FECHA_HORA.format(entrada.atZone(zona)) + " → "
                        + HORA.format(salida.atZone(zona)) + ". Motivo: " + motivo.strip());
    }

    @Transactional
    public void corregir(Long registroId, String entradaLocal, String salidaLocal, String motivo,
                         Long actorId, String actorCorreo) {
        RegistroTiempo r = cargar(registroId);
        if (r.estaAnulado()) {
            throw new ReglaNegocioException("No se puede corregir una jornada anulada.");
        }
        exigirMotivo(motivo);
        ZoneId zona = zonaDe(r.getEmpleado());
        Instant entradaNueva = requerir(parse(entradaLocal, zona), "La entrada es obligatoria.");
        Instant salidaNueva = parse(salidaLocal, zona); // opcional: dejarla abierta es valido
        if (salidaNueva != null && !salidaNueva.isAfter(entradaNueva)) {
            throw new ReglaNegocioException("La salida debe ser posterior a la entrada.");
        }
        correccionRepository.save(new CorreccionRegistro(r, actorId,
                r.getEntradaEn(), r.getSalidaEn(), entradaNueva, salidaNueva, motivo.strip()));
        r.corregir(entradaNueva, salidaNueva, LocalDate.ofInstant(entradaNueva, zona));
        registroRepository.save(r);
        recompensaService.recalcular(r.getEmpleado());
        auditoriaService.asistenciaCorreccion(actorId, actorCorreo, r.getEmpleado().getUsuario().getId(),
                "Corrección de jornada #" + r.getId() + ". Motivo: " + motivo.strip());
    }

    /**
     * Ajuste rápido de horas de una jornada cerrada: suma (o resta, si es negativo)
     * {@code horas} a la jornada desplazando su hora de salida, sin tener que teclear
     * los timestamps. Queda registrado como una corrección más (historial + auditoría).
     */
    @Transactional
    public void ajustarHoras(Long registroId, double horas, String motivo, Long actorId, String actorCorreo) {
        RegistroTiempo r = cargar(registroId);
        if (r.estaAnulado()) {
            throw new ReglaNegocioException("No se puede ajustar una jornada anulada.");
        }
        if (r.estaAbierto() || r.getSalidaEn() == null) {
            throw new ReglaNegocioException("No se puede ajustar una jornada abierta; ciérrala primero.");
        }
        if (horas == 0) {
            throw new ReglaNegocioException("Indica cuántas horas sumar o restar.");
        }
        exigirMotivo(motivo);
        Instant salidaNueva = r.getSalidaEn().plusSeconds(Math.round(horas * 3600));
        if (!salidaNueva.isAfter(r.getEntradaEn())) {
            throw new ReglaNegocioException("El ajuste dejaría la jornada en cero o negativa. Revisa las horas.");
        }
        correccionRepository.save(new CorreccionRegistro(r, actorId,
                r.getEntradaEn(), r.getSalidaEn(), r.getEntradaEn(), salidaNueva, motivo.strip()));
        r.corregir(r.getEntradaEn(), salidaNueva, r.getFechaLaboral());
        registroRepository.save(r);
        recompensaService.recalcular(r.getEmpleado());
        String signo = horas > 0 ? "+" : "";
        auditoriaService.asistenciaCorreccion(actorId, actorCorreo, r.getEmpleado().getUsuario().getId(),
                "Ajuste de " + signo + horas + " h en jornada #" + r.getId() + ". Motivo: " + motivo.strip());
    }

    @Transactional
    public void anular(Long registroId, String motivo, Long actorId, String actorCorreo) {
        RegistroTiempo r = cargar(registroId);
        if (r.estaAnulado()) {
            throw new ReglaNegocioException("La jornada ya está anulada.");
        }
        exigirMotivo(motivo);
        r.anular(reloj.instant(), actorId, motivo.strip());
        registroRepository.save(r);
        recompensaService.recalcular(r.getEmpleado());
        auditoriaService.asistenciaAnulacion(actorId, actorCorreo, r.getEmpleado().getUsuario().getId(),
                "Anulación de jornada #" + r.getId() + ". Motivo: " + motivo.strip());
    }

    // --- Internos ---

    private Specification<RegistroTiempo> spec(FiltroRegistros f) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (f.empleadoId() != null) {
                ps.add(cb.equal(root.get("empleado").get("id"), f.empleadoId()));
            }
            if (f.desde() != null) {
                ps.add(cb.greaterThanOrEqualTo(root.get("fechaLaboral"), f.desde()));
            }
            if (f.hasta() != null) {
                ps.add(cb.lessThanOrEqualTo(root.get("fechaLaboral"), f.hasta()));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }

    private RegistroAdminVista mapAdmin(RegistroTiempo r, int numCorrecciones) {
        ZoneId zona = zonaDe(r.getEmpleado());
        boolean abierto = r.estaAbierto();
        boolean anulado = r.estaAnulado();
        String estado = anulado ? "ANULADA" : (abierto ? "ABIERTA" : "CERRADA");
        String salida = r.getSalidaEn() != null ? HORA.format(r.getSalidaEn().atZone(zona)) : "—";
        // La duracion solo se muestra en jornadas cerradas y vigentes.
        String duracionTexto = (!abierto && !anulado && r.getSalidaEn() != null)
                ? duracion(Duration.between(r.getEntradaEn(), r.getSalidaEn())) : "—";
        return new RegistroAdminVista(
                r.getId(),
                r.getEmpleado().getId(),
                r.getEmpleado().getUsuario().getNombre(),
                FECHA.format(r.getFechaLaboral()),
                HORA.format(r.getEntradaEn().atZone(zona)),
                salida,
                duracionTexto,
                estado,
                r.getOrigen().etiqueta(),
                numCorrecciones,
                anulado,
                abierto);
    }

    private RegistroTiempo cargar(Long registroId) {
        return registroRepository.findById(registroId)
                .orElseThrow(() -> new ReglaNegocioException("Registro no encontrado."));
    }

    private Empleado cargarEmpleado(Long empleadoId) {
        return empleadoRepository.findById(empleadoId)
                .orElseThrow(() -> new ReglaNegocioException("Empleado no encontrado."));
    }

    private ZoneId zonaPorDefecto() {
        return ZoneId.of(propiedades.getZonaHorariaPorDefecto());
    }

    private ZoneId zonaDe(Empleado empleado) {
        return ZoneId.of(empleado.getZonaHoraria());
    }

    private String departamentoDe(Empleado e) {
        return e.getUsuario().getDepartamento() != null ? e.getUsuario().getDepartamento().getNombre() : "—";
    }

    /** Convierte "yyyy-MM-ddTHH:mm" (hora local del empleado) a Instant; null si viene vacio. */
    private Instant parse(String local, ZoneId zona) {
        if (local == null || local.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(local.strip(), INPUT).atZone(zona).toInstant();
        } catch (RuntimeException e) {
            throw new ReglaNegocioException("Fecha y hora no válidas.");
        }
    }

    private static Instant requerir(Instant valor, String mensaje) {
        if (valor == null) {
            throw new ReglaNegocioException(mensaje);
        }
        return valor;
    }

    private static void exigirMotivo(String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new ReglaNegocioException("El motivo es obligatorio.");
        }
    }

    private String rango(Instant entrada, Instant salida, ZoneId zona) {
        String e = FECHA_HORA.format(entrada.atZone(zona));
        String s = salida != null ? HORA.format(salida.atZone(zona)) : "abierta";
        return e + " → " + s;
    }

    /** Horas (centésimas) de una duración, p. ej. "1.50 h". */
    private static String duracion(Duration d) {
        return Horas.texto(Horas.centesimas(d));
    }
}
