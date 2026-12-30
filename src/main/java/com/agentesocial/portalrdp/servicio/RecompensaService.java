package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.AmbitoRegla;
import com.agentesocial.portalrdp.dominio.ConfiguracionRecompensa;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.EsquemaVacaciones;
import com.agentesocial.portalrdp.dominio.MovimientoVacaciones;
import com.agentesocial.portalrdp.dominio.ProgresoRecompensa;
import com.agentesocial.portalrdp.dominio.RegistroTiempo;
import com.agentesocial.portalrdp.dominio.ReglaVacaciones;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.repositorio.ConfiguracionRecompensaRepository;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.MovimientoVacacionesRepository;
import com.agentesocial.portalrdp.repositorio.ProgresoRecompensaRepository;
import com.agentesocial.portalrdp.repositorio.RegistroTiempoRepository;
import com.agentesocial.portalrdp.repositorio.ReglaVacacionesRepository;

/**
 * Sistema de recompensas de OnTheClock: cada N horas trabajadas se regala 1 hora
 * de vacaciones (regla configurable). El saldo se lleva en centesimas de hora en
 * un libro mayor; el canje es libre y fraccionable (el empleado agrega las horas
 * que quiera y guarda el resto, y puede cancelar un canje para recuperarlas).
 *
 * <p>La acumulacion se deriva del total de horas trabajadas mediante una marca de
 * agua de creditos ya otorgados, por lo que recalcular es idempotente y nunca
 * duplica ni retira horas ya ganadas.
 */
@Service
public class RecompensaService {

    /** Centesimas que concede 1 credito = 1 hora de vacaciones. */
    private static final int CENTESIMAS_POR_CREDITO = 100;

    /** Conversión global de la asignación fija: 1 día de vacaciones = 8 horas. */
    private static final int HORAS_POR_DIA = 8;

    /** Regla de vacaciones efectiva para un empleado (ya resuelta la precedencia). */
    public record ReglaEfectiva(EsquemaVacaciones esquema, int centesimasPorCredito, int diasPorAnio, boolean activo) {
        boolean esAsignacionFija() {
            return esquema == EsquemaVacaciones.ASIGNACION_FIJA;
        }
    }

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final EmpleadoService empleadoService;
    private final EmpleadoRepository empleadoRepository;
    private final RegistroTiempoRepository registroRepository;
    private final ConfiguracionRecompensaRepository configRepository;
    private final ProgresoRecompensaRepository progresoRepository;
    private final MovimientoVacacionesRepository movimientoRepository;
    private final ReglaVacacionesRepository reglaRepository;
    private final Clock reloj;

    public RecompensaService(EmpleadoService empleadoService,
                             EmpleadoRepository empleadoRepository,
                             RegistroTiempoRepository registroRepository,
                             ConfiguracionRecompensaRepository configRepository,
                             ProgresoRecompensaRepository progresoRepository,
                             MovimientoVacacionesRepository movimientoRepository,
                             ReglaVacacionesRepository reglaRepository,
                             Clock reloj) {
        this.empleadoService = empleadoService;
        this.empleadoRepository = empleadoRepository;
        this.registroRepository = registroRepository;
        this.configRepository = configRepository;
        this.progresoRepository = progresoRepository;
        this.movimientoRepository = movimientoRepository;
        this.reglaRepository = reglaRepository;
        this.reloj = reloj;
    }

    /**
     * Resuelve la regla de vacaciones efectiva de un empleado con precedencia
     * usuario &gt; departamento &gt; global (recompensa_config).
     */
    @Transactional(readOnly = true)
    public ReglaEfectiva reglaEfectiva(Empleado empleado) {
        Long usuarioId = empleado.getUsuario().getId();
        var porUsuario = reglaRepository.findByAmbitoAndReferenciaId(AmbitoRegla.USUARIO, usuarioId);
        if (porUsuario.isPresent()) {
            return aEfectiva(porUsuario.get());
        }
        if (empleado.getUsuario().getDepartamento() != null) {
            Long deptoId = empleado.getUsuario().getDepartamento().getId();
            var porDepto = reglaRepository.findByAmbitoAndReferenciaId(AmbitoRegla.DEPARTAMENTO, deptoId);
            if (porDepto.isPresent()) {
                return aEfectiva(porDepto.get());
            }
        }
        ConfiguracionRecompensa cfg = config();
        return new ReglaEfectiva(EsquemaVacaciones.ACUMULACION, cfg.getCentesimasPorCredito(), 0, cfg.isActivo());
    }

    private static ReglaEfectiva aEfectiva(ReglaVacaciones r) {
        if (r.getEsquema() == EsquemaVacaciones.ASIGNACION_FIJA) {
            return new ReglaEfectiva(EsquemaVacaciones.ASIGNACION_FIJA, 0,
                    r.getDiasPorAnio() != null ? r.getDiasPorAnio() : 0, true);
        }
        return new ReglaEfectiva(EsquemaVacaciones.ACUMULACION,
                r.getCentesimasPorCredito() != null ? r.getCentesimasPorCredito() : 0, 0, true);
    }

    // --- Acumulacion ---

    /**
     * Actualiza la acumulacion de recompensas del empleado a partir de sus horas
     * trabajadas y devuelve el total trabajado (centesimas). Idempotente: solo
     * otorga la diferencia respecto a lo ya acumulado y nunca retira creditos.
     * Se invoca al fichar salida y tras las correcciones del administrador.
     */
    @Transactional
    public long recalcular(Empleado empleado) {
        empleadoRepository.bloquearPorId(empleado.getId()); // serializa con canje/ajuste del mismo empleado
        ReglaEfectiva regla = reglaEfectiva(empleado);
        if (regla.esAsignacionFija()) {
            return recalcularAsignacionFija(empleado, regla);
        }
        long totalCent = totalTrabajadoCentesimas(empleado.getId());
        if (!regla.activo() || regla.centesimasPorCredito() <= 0) {
            return totalCent;
        }
        long creditosDebidos = totalCent / regla.centesimasPorCredito();
        ProgresoRecompensa progreso = progresoRepository.findByEmpleado_Id(empleado.getId())
                .orElseGet(() -> progresoRepository.save(new ProgresoRecompensa(empleado)));
        if (creditosDebidos > progreso.getCreditosOtorgados()) {
            long nuevos = creditosDebidos - progreso.getCreditosOtorgados();
            int centesimas = (int) (nuevos * CENTESIMAS_POR_CREDITO);
            movimientoRepository.save(MovimientoVacaciones.acumulacion(empleado, centesimas,
                    "Recompensa: +" + nuevos + " h por horas trabajadas", reloj.instant()));
            progreso.setCreditosOtorgados(creditosDebidos);
            progresoRepository.save(progreso);
        } else if (creditosDebidos < progreso.getCreditosOtorgados()) {
            // Las horas bajaron (p. ej. una jornada premiada se anuló): se retira el crédito
            // sobrante, pero SOLO lo que no se haya canjeado ya (nunca se deja el saldo en
            // negativo). Lo que el empleado ya gastó se conserva y queda el desfase en la
            // marca de agua, que solo se reduce por lo efectivamente retirado.
            long excedente = progreso.getCreditosOtorgados() - creditosDebidos;
            long saldoCent = movimientoRepository.saldoCentesimas(empleado.getId());
            long retirables = Math.max(0, Math.min(excedente, saldoCent / CENTESIMAS_POR_CREDITO));
            if (retirables > 0) {
                int centesimas = (int) (retirables * CENTESIMAS_POR_CREDITO);
                movimientoRepository.save(MovimientoVacaciones.ajuste(empleado, -centesimas,
                        "Recompensa: -" + retirables + " h por horas anuladas", reloj.instant(), null));
                progreso.setCreditosOtorgados(progreso.getCreditosOtorgados() - retirables);
                progresoRepository.save(progreso);
            }
        }
        return totalCent;
    }

    /**
     * Asignación fija: otorga N días × 8 h al año. Renovación el 1 de enero,
     * use-it-or-lose-it: al entrar un año nuevo el saldo se reinicia exactamente a
     * la bolsa del año (lo no usado del año anterior caduca). Idempotente por año.
     */
    private long recalcularAsignacionFija(Empleado empleado, ReglaEfectiva regla) {
        int anio = LocalDate.ofInstant(reloj.instant(), ZoneId.of(empleado.getZonaHoraria())).getYear();
        ProgresoRecompensa progreso = progresoRepository.findByEmpleado_Id(empleado.getId())
                .orElseGet(() -> progresoRepository.save(new ProgresoRecompensa(empleado)));
        Integer ultimo = progreso.getUltimoAnioAsignado();
        if (ultimo == null || ultimo < anio) {
            long bolsaCent = (long) regla.diasPorAnio() * HORAS_POR_DIA * CENTESIMAS_POR_CREDITO;
            long saldo = movimientoRepository.saldoCentesimas(empleado.getId());
            long delta = bolsaCent - saldo; // deja el saldo exactamente en la bolsa del año
            if (delta != 0) {
                movimientoRepository.save(MovimientoVacaciones.ajuste(empleado, (int) delta,
                        "Asignación " + anio + ": " + regla.diasPorAnio() + " días ("
                                + Horas.texto(bolsaCent) + ")", reloj.instant(), null));
            }
            progreso.setUltimoAnioAsignado(anio);
            progresoRepository.save(progreso);
        }
        return 0;
    }

    private long totalTrabajadoCentesimas(Long empleadoId) {
        long total = 0;
        for (RegistroTiempo r : registroRepository.findByEmpleado_IdAndSalidaEnIsNotNullAndAnuladoEnIsNull(empleadoId)) {
            total += Horas.centesimas(Duration.between(r.getEntradaEn(), r.getSalidaEn()));
        }
        return total;
    }

    // --- Vista del empleado ---

    /** Banco de vacaciones del empleado (recalcula la acumulacion al abrir la pantalla). */
    @Transactional
    public SaldoVacacionesVista saldo(Long usuarioId) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        long totalCent = recalcular(empleado);
        ReglaEfectiva regla = reglaEfectiva(empleado);
        ZoneId zona = ZoneId.of(empleado.getZonaHoraria());

        long saldoCent = movimientoRepository.saldoCentesimas(empleado.getId());

        boolean acumula = !regla.esAsignacionFija() && regla.activo() && regla.centesimasPorCredito() > 0;
        boolean activo;
        String reglaTexto;
        String progresoActual = Horas.texto(0);
        String progresoObjetivo = Horas.texto(0);
        int pct = 0;
        String faltan = Horas.texto(0);
        if (regla.esAsignacionFija()) {
            activo = true;
            reglaTexto = "Tienes " + regla.diasPorAnio() + " días de vacaciones al año (1 día = "
                    + HORAS_POR_DIA + " h). Se renueva el 1 de enero; lo no usado caduca.";
        } else if (acumula) {
            activo = true;
            int meta = regla.centesimasPorCredito();
            long restoCent = totalCent % meta;
            reglaTexto = "Cada " + Horas.texto(meta) + " trabajadas ganas 1 h de vacaciones.";
            progresoActual = Horas.texto(restoCent);
            progresoObjetivo = Horas.texto(meta);
            pct = (int) Math.min(100, Math.round(restoCent * 100.0 / meta));
            faltan = Horas.texto(meta - restoCent);
        } else {
            activo = false;
            reglaTexto = "La acumulacion de recompensas esta desactivada.";
        }

        List<MovimientoVacacionesVista> movimientos = new ArrayList<>();
        for (MovimientoVacaciones m : movimientoRepository.findByEmpleado_IdOrderByCreadoEnDesc(empleado.getId())) {
            boolean positivo = m.getCentesimas() >= 0;
            String signo = positivo ? "+" : "-";
            movimientos.add(new MovimientoVacacionesVista(
                    m.getId(),
                    FECHA_HORA.format(m.getCreadoEn().atZone(zona)),
                    m.getTipo().etiqueta(),
                    signo + Horas.texto(Math.abs(m.getCentesimas())),
                    positivo,
                    m.getNota(),
                    m.getFechaVacacion() != null ? FECHA.format(m.getFechaVacacion()) : null,
                    m.estaAnulado(),
                    m.esCanje() && !m.estaAnulado()));
        }

        return new SaldoVacacionesVista(Horas.texto(saldoCent), saldoCent, activo, acumula,
                reglaTexto, progresoActual, progresoObjetivo, pct, faltan, movimientos);
    }

    /**
     * Canje de vacaciones: descuenta {@code horasTexto} horas del saldo y las imputa
     * al dia {@code fecha}. Automatico (sin aprobacion). Permite fracciones, de modo
     * que el empleado puede agregar solo una parte y guardar el resto.
     */
    @Transactional
    public void canjear(Long usuarioId, LocalDate fecha, String horasTexto, String nota) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        if (fecha == null) {
            throw new ReglaNegocioException("Indica la fecha de las vacaciones.");
        }
        LocalDate hoy = LocalDate.ofInstant(reloj.instant(), ZoneId.of(empleado.getZonaHoraria()));
        if (!fecha.isAfter(hoy)) {
            throw new ReglaNegocioException("La fecha de las vacaciones debe ser posterior a hoy.");
        }
        int centesimas = horasPositivasACentesimas(horasTexto);
        empleadoRepository.bloquearPorId(empleado.getId()); // mutex por empleado: evita canjes concurrentes sobre el mismo saldo
        long saldo = movimientoRepository.saldoCentesimas(empleado.getId());
        if (centesimas > saldo) {
            throw new ReglaNegocioException("No tienes saldo suficiente. Disponible: " + Horas.texto(saldo) + ".");
        }
        movimientoRepository.save(MovimientoVacaciones.canje(empleado, centesimas, fecha,
                limpiar(nota), reloj.instant()));
    }

    /** Cancela un canje propio (no anulado) y recupera las horas en el saldo. */
    @Transactional
    public void anularCanje(Long usuarioId, Long movimientoId) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        MovimientoVacaciones m = movimientoRepository.findById(movimientoId)
                .orElseThrow(() -> new ReglaNegocioException("Movimiento no encontrado."));
        if (!m.getEmpleado().getId().equals(empleado.getId())) {
            throw new ReglaNegocioException("Ese movimiento no es tuyo.");
        }
        if (!m.esCanje()) {
            throw new ReglaNegocioException("Solo puedes cancelar un canje de vacaciones.");
        }
        empleadoRepository.bloquearPorId(empleado.getId()); // serializa con canje/ajuste concurrentes del mismo empleado
        if (m.estaAnulado()) {
            throw new ReglaNegocioException("Ese canje ya estaba cancelado.");
        }
        m.anular(reloj.instant(), usuarioId);
        movimientoRepository.save(m);
    }

    // --- Administracion ---

    @Transactional(readOnly = true)
    public RecompensaConfigVista configVista() {
        ConfiguracionRecompensa cfg = config();
        return new RecompensaConfigVista(horasTexto(cfg.getCentesimasPorCredito()), cfg.isActivo());
    }

    /** Cambia la regla: horas trabajadas por cada hora de vacaciones y si esta activa. */
    @Transactional
    public void actualizarConfig(String horasPorCredito, boolean activo, Long actorId) {
        int centesimas = horasPositivasACentesimas(horasPorCredito);
        config().actualizar(centesimas, activo, reloj.instant(), actorId);
    }

    /** Saldo de vacaciones de cada empleado, para el panel de administracion. */
    @Transactional(readOnly = true)
    public List<SaldoEmpleadoVista> saldos() {
        Map<Long, Long> porEmpleado = new HashMap<>();
        for (Object[] fila : movimientoRepository.saldoPorEmpleado()) {
            porEmpleado.put((Long) fila[0], ((Number) fila[1]).longValue());
        }
        List<SaldoEmpleadoVista> filas = new ArrayList<>();
        for (Empleado e : empleadoRepository.listarConUsuario()) {
            long saldo = porEmpleado.getOrDefault(e.getId(), 0L);
            String depto = e.getUsuario().getDepartamento() != null
                    ? e.getUsuario().getDepartamento().getNombre() : "—";
            ReglaEfectiva regla = reglaEfectiva(e);
            String esquemaTexto = regla.esAsignacionFija()
                    ? regla.diasPorAnio() + " días/año"
                    : (regla.activo() && regla.centesimasPorCredito() > 0
                        ? "1 h cada " + Horas.texto(regla.centesimasPorCredito())
                        : "Sin acumulación");
            filas.add(new SaldoEmpleadoVista(e.getId(), e.getUsuario().getNombre(), depto,
                    esquemaTexto, Horas.texto(saldo), saldo));
        }
        return filas;
    }

    /** Ajuste manual de saldo de un empleado (positivo o negativo) con nota obligatoria. */
    @Transactional
    public void ajuste(Long empleadoId, String horasTexto, String nota, Long actorId) {
        Empleado empleado = empleadoRepository.findById(empleadoId)
                .orElseThrow(() -> new ReglaNegocioException("Empleado no encontrado."));
        if (nota == null || nota.isBlank()) {
            throw new ReglaNegocioException("El motivo del ajuste es obligatorio.");
        }
        int centesimas = horasConSignoACentesimas(horasTexto);
        if (centesimas == 0) {
            throw new ReglaNegocioException("El ajuste no puede ser cero.");
        }
        empleadoRepository.bloquearPorId(empleadoId); // mutex por empleado: el chequeo de saldo y la escritura son atómicos
        if (centesimas < 0) {
            long saldo = movimientoRepository.saldoCentesimas(empleadoId);
            if (-(long) centesimas > saldo) {
                throw new ReglaNegocioException("El ajuste dejaria el saldo en negativo. Disponible: "
                        + Horas.texto(saldo) + ".");
            }
        }
        movimientoRepository.save(MovimientoVacaciones.ajuste(empleado, centesimas, nota.strip(),
                reloj.instant(), actorId));
    }

    // --- Internos ---

    private ConfiguracionRecompensa config() {
        return configRepository.findById(ConfiguracionRecompensa.ID)
                .orElseGet(() -> configRepository.save(new ConfiguracionRecompensa(4000)));
    }

    /** Convierte un texto de horas (decimal, > 0) a centesimas de hora. */
    private static int horasPositivasACentesimas(String texto) {
        int c = horasConSignoACentesimas(texto);
        if (c <= 0) {
            throw new ReglaNegocioException("Indica una cantidad de horas mayor que cero.");
        }
        return c;
    }

    /** Convierte un texto de horas (decimal, admite signo) a centesimas de hora. */
    private static int horasConSignoACentesimas(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new ReglaNegocioException("Indica una cantidad de horas.");
        }
        try {
            double horas = Double.parseDouble(texto.strip().replace(',', '.'));
            return (int) Math.round(horas * 100.0);
        } catch (NumberFormatException e) {
            throw new ReglaNegocioException("La cantidad de horas no es valida.");
        }
    }

    private static String horasTexto(int centesimas) {
        double horas = centesimas / 100.0;
        if (horas == Math.rint(horas)) {
            return String.valueOf((long) horas);
        }
        return String.format(Locale.US, "%.2f", horas);
    }

    private static String limpiar(String nota) {
        if (nota == null || nota.isBlank()) {
            return null;
        }
        return nota.strip();
    }
}
