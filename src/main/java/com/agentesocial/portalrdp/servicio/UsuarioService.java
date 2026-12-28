package com.agentesocial.portalrdp.servicio;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.agentesocial.portalrdp.dominio.Departamento;
import com.agentesocial.portalrdp.dominio.Modulo;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.excepcion.AccesoDenegadoException;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.repositorio.ComputadoraRepository;
import com.agentesocial.portalrdp.repositorio.DepartamentoRepository;
import com.agentesocial.portalrdp.repositorio.UsuarioRepository;

/**
 * Casos de uso sobre usuarios: resolver el login (OIDC/dev) y la administracion
 * (alta, edicion, activar/desactivar). Registra auditoria en cada cambio.
 */
@Service
public class UsuarioService {

    private static final Pattern CORREO = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    // IPv4 con octetos 0-255. El agente solo reporta IPv4 (WTSClientAddress, AF_INET); en el
    // tailnet es la 100.x del dispositivo. No se restringe a 100.64.0.0/10 por si se usan otros
    // rangos privados, pero el formato sí se valida.
    private static final Pattern IPV4 = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");

    private final UsuarioRepository usuarioRepository;
    private final DepartamentoRepository departamentoRepository;
    private final ComputadoraRepository computadoraRepository;
    private final AuditoriaService auditoriaService;
    private final EmpleadoService empleadoService;
    private final AccesoModuloService accesoModuloService;
    private final com.agentesocial.portalrdp.repositorio.PreferenciasRdpRepository preferenciasRdpRepository;
    private final com.agentesocial.portalrdp.repositorio.AccesoTemporalRepository accesoTemporalRepository;
    private final com.agentesocial.portalrdp.repositorio.LanzamientoRepository lanzamientoRepository;
    private final com.agentesocial.portalrdp.repositorio.OrdenAgenteRepository ordenAgenteRepository;
    private final com.agentesocial.portalrdp.repositorio.SesionRdpRepository sesionRdpRepository;

    public UsuarioService(UsuarioRepository usuarioRepository,
                          DepartamentoRepository departamentoRepository,
                          ComputadoraRepository computadoraRepository,
                          AuditoriaService auditoriaService,
                          EmpleadoService empleadoService,
                          AccesoModuloService accesoModuloService,
                          com.agentesocial.portalrdp.repositorio.PreferenciasRdpRepository preferenciasRdpRepository,
                          com.agentesocial.portalrdp.repositorio.AccesoTemporalRepository accesoTemporalRepository,
                          com.agentesocial.portalrdp.repositorio.LanzamientoRepository lanzamientoRepository,
                          com.agentesocial.portalrdp.repositorio.OrdenAgenteRepository ordenAgenteRepository,
                          com.agentesocial.portalrdp.repositorio.SesionRdpRepository sesionRdpRepository) {
        this.usuarioRepository = usuarioRepository;
        this.departamentoRepository = departamentoRepository;
        this.computadoraRepository = computadoraRepository;
        this.auditoriaService = auditoriaService;
        this.empleadoService = empleadoService;
        this.accesoModuloService = accesoModuloService;
        this.preferenciasRdpRepository = preferenciasRdpRepository;
        this.accesoTemporalRepository = accesoTemporalRepository;
        this.lanzamientoRepository = lanzamientoRepository;
        this.ordenAgenteRepository = ordenAgenteRepository;
        this.sesionRdpRepository = sesionRdpRepository;
    }

    /** Cantidad de computadoras del departamento indicado (métrica para el detalle). */
    @Transactional(readOnly = true)
    public long computadorasEnDepartamento(Long departamentoId) {
        return departamentoId == null ? 0 : computadoraRepository.countByDepartamento_Id(departamentoId);
    }

    /** Nombre del departamento del usuario (para acotar al manager de departamento). */
    @Transactional(readOnly = true)
    public String departamentoNombreDe(Long usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .map(u -> u.getDepartamento() != null ? u.getDepartamento().getNombre() : null)
                .orElse(null);
    }

    public static String normalizarCorreo(String correo) {
        return correo == null ? null : correo.trim().toLowerCase(Locale.ROOT);
    }

    // --- Login ---

    @Transactional(readOnly = true)
    public Optional<Usuario> buscarActivoPorCorreo(String correo) {
        return usuarioRepository.findByCorreo(normalizarCorreo(correo)).filter(Usuario::isActivo);
    }

    @Transactional(readOnly = true)
    public List<Usuario> listarActivos() {
        return usuarioRepository.findByActivoTrueOrderByNombreAsc();
    }

    @Transactional
    public Usuario registrarIngresoGoogle(String correo, String googleSub) {
        String correoNormalizado = normalizarCorreo(correo);
        Usuario usuario = usuarioRepository.findByCorreo(correoNormalizado)
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new AccesoDenegadoException(
                        "No existe un usuario activo con el correo indicado"));
        if (StringUtils.hasText(googleSub) && !googleSub.equals(usuario.getGoogleSub())) {
            usuario.setGoogleSub(googleSub);
        }
        return usuario;
    }

    // --- Administracion (A1, A2, A3) ---

    @Transactional(readOnly = true)
    public List<UsuarioVista> listar() {
        Map<Long, Set<String>> accesosPorUsuario = accesoModuloService.autoridadesPorUsuario();
        List<UsuarioVista> vistas = new ArrayList<>();
        for (Usuario u : usuarioRepository.findAllByOrderByNombreAsc()) {
            vistas.add(aVista(u, accesosPorUsuario.getOrDefault(u.getId(), Set.of())));
        }
        return vistas;
    }

    @Transactional(readOnly = true)
    public UsuariosResumen resumen() {
        List<Usuario> todos = usuarioRepository.findAllByOrderByNombreAsc();
        long activos = todos.stream().filter(Usuario::isActivo).count();
        // "Admins" = usuarios que administran el portal (usuarios, departamentos, auditoría).
        long admins = accesoModuloService.contarUsuariosConModulo(Modulo.PORTAL);
        long departamentos = departamentoRepository.count();
        return new UsuariosResumen(todos.size(), activos, todos.size() - activos, admins, departamentos);
    }

    @Transactional(readOnly = true)
    public UsuarioVista obtener(Long id) {
        return aVista(cargar(id), accesoModuloService.autoridadesDe(id));
    }

    @Transactional
    public Long crear(String nombre, String correo, Long departamentoId, Collection<String> accesos,
                      Long actorId, String actorCorreo) {
        String n = limpiar(nombre);
        String c = normalizarCorreo(correo);
        if (!StringUtils.hasText(n)) {
            throw new ReglaNegocioException("El nombre es obligatorio.");
        }
        if (c == null || !CORREO.matcher(c).matches()) {
            throw new ReglaNegocioException("El correo no tiene un formato válido.");
        }
        usuarioRepository.findByCorreo(c).ifPresent(existente -> {
            if (existente.isActivo()) {
                throw new ReglaNegocioException("Ya existe un usuario con ese correo.");
            }
            throw new ReglaNegocioException(
                    "Ya existe un usuario inactivo con ese correo; actívalo desde su detalle.");
        });
        Departamento departamento = cargarDepartamento(departamentoId);

        Usuario usuario = new Usuario(n, c, departamento);
        usuarioRepository.save(usuario);
        // Todo usuario es empleado (incluidos admin y managers): se le crea el perfil al alta.
        empleadoService.crearPara(usuario);
        accesoModuloService.reemplazar(usuario, accesos);
        auditoriaService.cambioUsuario(actorId, actorCorreo, usuario.getId(),
                "Alta de usuario: " + n + " <" + c + "> depto=" + departamento.getNombre()
                        + " accesos=" + resumenAccesos(usuario.getId()));
        return usuario.getId();
    }

    @Transactional
    public void actualizar(Long id, String nombre, Long departamentoId, Collection<String> accesos,
                           Long actorId, String actorCorreo) {
        Usuario usuario = cargar(id);
        String n = limpiar(nombre);
        if (!StringUtils.hasText(n)) {
            throw new ReglaNegocioException("El nombre es obligatorio.");
        }
        Departamento departamento = cargarDepartamento(departamentoId);
        String accesosAntes = resumenAccesos(id);
        String antes = usuario.getNombre() + " / " + usuario.getDepartamento().getNombre()
                + " / accesos=" + accesosAntes;
        usuario.setNombre(n);
        usuario.setDepartamento(departamento);
        accesoModuloService.reemplazar(usuario, accesos);
        auditoriaService.cambioUsuario(actorId, actorCorreo, id,
                "Edición de usuario: [" + antes + "] -> [" + n + " / " + departamento.getNombre()
                        + " / accesos=" + resumenAccesos(id) + "]");
    }

    /** Texto compacto de las concesiones de un usuario, para la auditoría. */
    private String resumenAccesos(Long usuarioId) {
        Set<String> accesos = accesoModuloService.autoridadesDe(usuarioId);
        return accesos.isEmpty() ? "(ninguno)" : String.join(", ", accesos);
    }

    @Transactional
    public void cambiarEstado(Long id, boolean activo, Long actorId, String actorCorreo) {
        if (!activo && id.equals(actorId)) {
            throw new ReglaNegocioException("No puedes desactivar tu propia cuenta.");
        }
        Usuario usuario = cargar(id);
        usuario.setActivo(activo);
        auditoriaService.cambioUsuario(actorId, actorCorreo, id,
                (activo ? "Reactivación" : "Baja") + " de usuario: " + usuario.getCorreo());
    }

    /**
     * Asigna (o limpia, si llega vacío) la IP de Tailscale del usuario. Esta IP permite atribuir
     * una sesión RDP entrante a este empleado sin lanzar desde el portal (V20). Valida formato
     * IPv4 y unicidad: ninguna otra cuenta puede tener la misma IP asignada.
     */
    @Transactional
    public void asignarIpTailscale(Long id, String ip, Long actorId, String actorCorreo) {
        Usuario usuario = cargar(id);
        String limpia = limpiar(ip);
        String nueva = StringUtils.hasText(limpia) ? limpia : null;
        if (nueva != null && !IPV4.matcher(nueva).matches()) {
            throw new ReglaNegocioException("La IP de Tailscale no tiene un formato IPv4 válido.");
        }
        if (nueva != null) {
            usuarioRepository.findByIpTailscaleAndActivoTrue(nueva).ifPresent(otro -> {
                if (!otro.getId().equals(id)) {
                    throw new ReglaNegocioException(
                            "Esa IP ya está asignada a otro usuario (" + otro.getCorreo() + ").");
                }
            });
        }
        String antes = usuario.getIpTailscale() == null ? "(sin IP)" : usuario.getIpTailscale();
        usuario.setIpTailscale(nueva);
        auditoriaService.cambioUsuario(actorId, actorCorreo, id,
                "IP de Tailscale: [" + antes + "] -> [" + (nueva == null ? "(sin IP)" : nueva) + "]");
    }

    /**
     * Elimina DEFINITIVAMENTE un usuario y sus datos operativos asociados: preferencias,
     * accesos temporales (los suyos y los que otorgó a otros), lanzamientos y órdenes que
     * creó. Las sesiones de las PCs se conservan, pero pierden la atribución a este usuario.
     * La bitácora de auditoría NO se borra: queda como historial (la FK se quitó en V11) y se
     * añade un evento del propio borrado. Acción irreversible (A2 "dar de baja" sigue siendo
     * el camino reversible; esto es el borrado total).
     */
    @Transactional
    public void eliminar(Long id, Long actorId, String actorCorreo) {
        if (id.equals(actorId)) {
            throw new ReglaNegocioException("No puedes eliminar tu propia cuenta.");
        }
        Usuario usuario = cargar(id);
        // Auditoría primero: queda constancia con el correo aunque la fila desaparezca.
        auditoriaService.usuarioEliminado(actorId, actorCorreo, id,
                "Eliminación definitiva de usuario: " + usuario.getCorreo());
        // Limpiar lo que lo referencia por clave foránea (datos operativos, no auditoría).
        preferenciasRdpRepository.eliminarPorUsuario(id);
        accesoTemporalRepository.eliminarPorUsuarioOOtorgante(id);
        lanzamientoRepository.eliminarPorUsuario(id);
        ordenAgenteRepository.eliminarPorCreador(id);
        sesionRdpRepository.desatribuirUsuario(id);
        usuarioRepository.delete(usuario);
    }

    private Usuario cargar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ReglaNegocioException("El usuario no existe."));
    }

    private Departamento cargarDepartamento(Long departamentoId) {
        if (departamentoId == null) {
            throw new ReglaNegocioException("El departamento es obligatorio.");
        }
        return departamentoRepository.findById(departamentoId)
                .orElseThrow(() -> new ReglaNegocioException("El departamento no existe."));
    }

    private static UsuarioVista aVista(Usuario u, Set<String> accesos) {
        return new UsuarioVista(u.getId(), u.getNombre(), u.getCorreo(),
                u.getDepartamento().getId(), u.getDepartamento().getNombre(), u.isActivo(),
                u.getIpTailscale(), accesos);
    }

    private static String limpiar(String valor) {
        return valor == null ? null : valor.trim();
    }
}
