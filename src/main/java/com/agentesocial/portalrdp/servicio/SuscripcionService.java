package com.agentesocial.portalrdp.servicio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.ModeloCostoSuscripcion;
import com.agentesocial.portalrdp.dominio.Suscripcion;
import com.agentesocial.portalrdp.dominio.SuscripcionAcceso;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.Cifrador;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.SuscripcionAccesoRepository;
import com.agentesocial.portalrdp.repositorio.SuscripcionRepository;
import com.agentesocial.portalrdp.repositorio.UsuarioRepository;

/**
 * Catálogo de suscripciones/licencias (módulo Suscripciones): costo recurrente,
 * utilización de asientos, desperdicio, renovaciones, credenciales cifradas y
 * acceso por usuario. La moneda siempre es USD.
 */
@Service
public class SuscripcionService {

    private static final int DIAS_RENOVACION = 60;
    private static final String MONEDA = "USD";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final SuscripcionRepository repositorio;
    private final SuscripcionAccesoRepository accesoRepository;
    private final UsuarioRepository usuarioRepository;
    private final Cifrador cifrador;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public SuscripcionService(SuscripcionRepository repositorio,
                              SuscripcionAccesoRepository accesoRepository,
                              UsuarioRepository usuarioRepository,
                              Cifrador cifrador,
                              PropiedadesAsistencia propiedades,
                              Clock reloj) {
        this.repositorio = repositorio;
        this.accesoRepository = accesoRepository;
        this.usuarioRepository = usuarioRepository;
        this.cifrador = cifrador;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public SuscripcionesVista panel() {
        LocalDate hoy = hoy();

        long mensual = 0;
        long comprometido = 0;
        long desperdicio = 0;
        int comprados = 0;
        int usados = 0;
        int activas = 0;
        List<RenovacionVista> renovaciones = new ArrayList<>();
        List<SuscripcionVista> filas = new ArrayList<>();

        // Nombres de usuario para mostrar los concesionarios.
        Map<Long, String> nombres = new HashMap<>();
        List<UsuarioOpcionVista> usuarios = new ArrayList<>();
        for (Usuario u : usuarioRepository.findByActivoTrueOrderByNombreAsc()) {
            nombres.put(u.getId(), u.getNombre());
            usuarios.add(new UsuarioOpcionVista(u.getId(), u.getNombre(), u.getCorreo()));
        }

        for (Suscripcion s : repositorio.findAllByOrderByActivaDescNombreAsc()) {
            boolean vigente = s.recurrenteVigente(hoy);
            if (vigente) {
                activas++;
                mensual += s.costoMensualCentavos();
                if (s.isRenovacionAutomatica()) {
                    comprometido += s.costoMensualCentavos();
                }
                desperdicio += s.desperdicioMensualCentavos();
                if (s.porAsiento()) {
                    comprados += s.getAsientosComprados();
                    usados += s.getAsientosUsados();
                }
                if (s.getFechaRenovacion() != null) {
                    long dias = ChronoUnit.DAYS.between(hoy, s.getFechaRenovacion());
                    if (dias >= 0 && dias <= DIAS_RENOVACION) {
                        renovaciones.add(new RenovacionVista(s.getNombre(), FECHA.format(s.getFechaRenovacion()),
                                (int) dias, moneda(s.costoMensualCentavos())));
                    }
                }
            }
            filas.add(mapVista(s, hoy, nombres));
        }

        renovaciones.sort((a, b) -> Integer.compare(a.dias(), b.dias()));
        int utilizacion = comprados > 0 ? (int) Math.round(usados * 100.0 / comprados) : 0;

        return new SuscripcionesVista(
                moneda(mensual), moneda(mensual * 12L), moneda(comprometido),
                activas, comprados, usados, utilizacion,
                moneda(desperdicio), moneda(desperdicio * 12L),
                renovaciones, filas, usuarios);
    }

    /** Gasto mensual recurrente VIGENTE de suscripciones (centavos). Para el resumen de Finanzas. */
    @Transactional(readOnly = true)
    public long gastoMensualCentavos() {
        LocalDate hoy = hoy();
        long total = 0;
        for (Suscripcion s : repositorio.findByActivaTrue()) {
            if (s.recurrenteVigente(hoy)) {
                total += s.costoMensualCentavos();
            }
        }
        return total;
    }

    @Transactional(readOnly = true)
    public long desperdicioMensualCentavos() {
        LocalDate hoy = hoy();
        long total = 0;
        for (Suscripcion s : repositorio.findByActivaTrue()) {
            if (s.recurrenteVigente(hoy)) {
                total += s.desperdicioMensualCentavos();
            }
        }
        return total;
    }

    @Transactional(readOnly = true)
    public int activas() {
        LocalDate hoy = hoy();
        return (int) repositorio.findByActivaTrue().stream().filter(s -> s.recurrenteVigente(hoy)).count();
    }

    // --- Credenciales del empleado ---

    @Transactional(readOnly = true)
    public List<MisCredencialVista> misCredenciales(Long usuarioId) {
        List<MisCredencialVista> out = new ArrayList<>();
        for (SuscripcionAcceso a : accesoRepository.findByUsuarioId(usuarioId)) {
            Suscripcion s = a.getSuscripcion();
            out.add(new MisCredencialVista(s.getId(), s.getNombre(), s.getProveedor(), s.getCorreo(),
                    s.tieneCredencial()));
        }
        out.sort((x, y) -> x.nombre().compareToIgnoreCase(y.nombre()));
        return out;
    }

    /** Devuelve la contraseña en claro si el usuario es admin global/portal o tiene acceso concedido. */
    @Transactional(readOnly = true)
    public String revelar(Long suscripcionId, Long usuarioId, boolean esAdmin) {
        Suscripcion s = repositorio.findById(suscripcionId)
                .orElseThrow(() -> new ReglaNegocioException("Suscripción no encontrada."));
        if (!esAdmin && !accesoRepository.existsBySuscripcion_IdAndUsuarioId(suscripcionId, usuarioId)) {
            throw new ReglaNegocioException("No tienes acceso a esta credencial.");
        }
        if (!s.tieneCredencial()) {
            throw new ReglaNegocioException("Esta suscripción no tiene contraseña guardada.");
        }
        return cifrador.descifrar(s.getCredencialCifrada());
    }

    // --- Altas/ediciones ---

    @Transactional
    public void crear(SuscripcionDatos d, Long actorId) {
        Suscripcion s = new Suscripcion(exigirNombre(d.nombre()), modeloDe(d), cicloDe(d), MONEDA, actorId);
        aplicar(s, d, true);
        repositorio.save(s);
        guardarAccesos(s, d.accesos());
    }

    @Transactional
    public void editar(Long id, SuscripcionDatos d) {
        Suscripcion s = repositorio.findById(id)
                .orElseThrow(() -> new ReglaNegocioException("Suscripción no encontrada."));
        aplicar(s, d, false);
        repositorio.save(s);
        guardarAccesos(s, d.accesos());
    }

    @Transactional
    public void eliminar(Long id) {
        if (!repositorio.existsById(id)) {
            throw new ReglaNegocioException("Suscripción no encontrada.");
        }
        accesoRepository.deleteBySuscripcion_Id(id);
        repositorio.deleteById(id);
    }

    // --- Internos ---

    private void aplicar(Suscripcion s, SuscripcionDatos d, boolean nueva) {
        String nombre = exigirNombre(d.nombre());
        ModeloCostoSuscripcion modelo = modeloDe(d);
        long monto = 0;
        long precioAsiento = 0;
        int comprados = Math.max(0, d.asientosComprados());
        int usados = Math.max(0, d.asientosUsados());
        if (modelo == ModeloCostoSuscripcion.POR_ASIENTO) {
            precioAsiento = parseMonto(d.precioAsiento(), "El precio por asiento es obligatorio.");
            if (comprados <= 0) {
                throw new ReglaNegocioException("Indica cuántos asientos se contrataron.");
            }
        } else {
            monto = parseMonto(d.monto(), "El monto por ciclo es obligatorio.");
        }
        if (usados > comprados) {
            throw new ReglaNegocioException("Los asientos usados no pueden superar a los comprados.");
        }
        s.editar(nombre, limpiar(d.proveedor()), limpiar(d.categoria()), modelo, cicloDe(d),
                monto, precioAsiento, comprados, usados, MONEDA,
                d.fechaInicio(), d.fechaRenovacion(), d.activa(), d.renovacionAutomatica(),
                limpiar(d.correo()), limpiar(d.nota()));
        // Contraseña: solo escritura. Se guarda cifrada si se escribió algo; en edición
        // vacía se conserva la existente.
        if (d.password() != null && !d.password().isBlank()) {
            s.setCredencialCifrada(cifrador.cifrar(d.password().strip()));
        }
    }

    private void guardarAccesos(Suscripcion s, List<Long> usuarioIds) {
        accesoRepository.deleteBySuscripcion_Id(s.getId());
        if (usuarioIds == null) {
            return;
        }
        for (Long uid : usuarioIds.stream().distinct().toList()) {
            if (uid != null && usuarioRepository.existsById(uid)) {
                accesoRepository.save(new SuscripcionAcceso(s, uid));
            }
        }
    }

    private SuscripcionVista mapVista(Suscripcion s, LocalDate hoy, Map<Long, String> nombres) {
        int utilizacion = s.porAsiento() && s.getAsientosComprados() > 0
                ? (int) Math.round(s.getAsientosUsados() * 100.0 / s.getAsientosComprados()) : 0;
        Integer dias = s.getFechaRenovacion() != null
                ? (int) ChronoUnit.DAYS.between(hoy, s.getFechaRenovacion()) : null;
        long desp = s.desperdicioMensualCentavos();

        List<Long> grantIds = new ArrayList<>();
        List<String> granteeNombres = new ArrayList<>();
        for (SuscripcionAcceso a : accesoRepository.findBySuscripcion_Id(s.getId())) {
            grantIds.add(a.getUsuarioId());
            granteeNombres.add(nombres.getOrDefault(a.getUsuarioId(), "usuario #" + a.getUsuarioId()));
        }

        return new SuscripcionVista(
                s.getId(), s.getNombre(), s.getProveedor(), s.getCategoria(),
                s.getModeloCosto().etiqueta(), s.getCiclo().etiqueta(),
                moneda(s.costoMensualCentavos()), moneda(s.costoAnualCentavos()),
                s.porAsiento(), s.getAsientosComprados(), s.getAsientosUsados(), s.asientosLibres(),
                utilizacion, moneda(desp), desp > 0,
                s.getFechaRenovacion() != null ? FECHA.format(s.getFechaRenovacion()) : null, dias,
                s.isActiva(), s.isRenovacionAutomatica(), s.vencidaSinAutorenovar(hoy),
                s.getCorreo(), s.tieneCredencial(),
                granteeNombres.isEmpty() ? null : String.join(", ", granteeNombres), s.getNota(),
                s.getModeloCosto().name(), s.getCiclo().name(),
                decimal(s.getMontoCentavos()), decimal(s.getPrecioAsientoCentavos()),
                s.getFechaInicio() != null ? s.getFechaInicio().toString() : "",
                s.getFechaRenovacion() != null ? s.getFechaRenovacion().toString() : "",
                grantIds);
    }

    private LocalDate hoy() {
        return LocalDate.ofInstant(reloj.instant(), ZoneId.of(propiedades.getZonaHorariaPorDefecto()));
    }

    private static ModeloCostoSuscripcion modeloDe(SuscripcionDatos d) {
        if (d.modelo() == null) {
            throw new ReglaNegocioException("El modelo de costo es obligatorio.");
        }
        return d.modelo();
    }

    private static com.agentesocial.portalrdp.dominio.CicloFacturacion cicloDe(SuscripcionDatos d) {
        if (d.ciclo() == null) {
            throw new ReglaNegocioException("El ciclo de facturación es obligatorio.");
        }
        return d.ciclo();
    }

    private String exigirNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("El nombre de la suscripción es obligatorio.");
        }
        return nombre.strip();
    }

    private static long parseMonto(String monto, String mensajeVacio) {
        if (monto == null || monto.isBlank()) {
            throw new ReglaNegocioException(mensajeVacio);
        }
        try {
            long centavos = new BigDecimal(monto.strip().replace(",", ""))
                    .movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
            if (centavos <= 0) {
                throw new ReglaNegocioException("El monto debe ser mayor que cero.");
            }
            return centavos;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new ReglaNegocioException("Monto no válido.");
        }
    }

    private static String limpiar(String v) {
        return v == null || v.isBlank() ? null : v.strip();
    }

    private static String decimal(long centavos) {
        return centavos > 0 ? String.format(Locale.US, "%.2f", centavos / 100.0) : "";
    }

    private static String moneda(long centavos) {
        return "$" + String.format(Locale.US, "%,.2f", centavos / 100.0) + " " + MONEDA;
    }
}
