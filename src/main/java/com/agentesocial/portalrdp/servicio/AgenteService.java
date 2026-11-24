package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.agentesocial.portalrdp.api.dto.LatidoRequest;
import com.agentesocial.portalrdp.api.dto.LatidoResponse;
import com.agentesocial.portalrdp.api.dto.OrdenDto;
import com.agentesocial.portalrdp.api.dto.SesionDto;
import com.agentesocial.portalrdp.dominio.Computadora;
import com.agentesocial.portalrdp.dominio.EstadoLanzamiento;
import com.agentesocial.portalrdp.dominio.EstadoOrden;
import com.agentesocial.portalrdp.dominio.EstadoSesion;
import com.agentesocial.portalrdp.dominio.OrdenAgente;
import com.agentesocial.portalrdp.dominio.SesionRdp;
import com.agentesocial.portalrdp.dominio.TipoLanzamiento;
import com.agentesocial.portalrdp.excepcion.AgenteNoAutorizadoException;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.Tokens;
import com.agentesocial.portalrdp.repositorio.ComputadoraRepository;
import com.agentesocial.portalrdp.repositorio.LanzamientoRepository;
import com.agentesocial.portalrdp.repositorio.OrdenAgenteRepository;
import com.agentesocial.portalrdp.repositorio.SesionRdpRepository;
import com.agentesocial.portalrdp.repositorio.UsuarioRepository;

/**
 * Procesa el latido del agente de una PC: autentica por token por PC (hash),
 * actualiza el último latido y reconcilia las sesiones reportadas (docs/decisiones.md 8, 12).
 */
@Service
public class AgenteService {

    private final ComputadoraRepository computadoraRepository;
    private final SesionRdpRepository sesionRepository;
    private final OrdenAgenteRepository ordenRepository;
    private final LanzamientoRepository lanzamientoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final Clock reloj;

    public AgenteService(ComputadoraRepository computadoraRepository,
                         SesionRdpRepository sesionRepository,
                         OrdenAgenteRepository ordenRepository,
                         LanzamientoRepository lanzamientoRepository,
                         UsuarioRepository usuarioRepository,
                         AuditoriaService auditoriaService,
                         Clock reloj) {
        this.computadoraRepository = computadoraRepository;
        this.sesionRepository = sesionRepository;
        this.ordenRepository = ordenRepository;
        this.lanzamientoRepository = lanzamientoRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaService = auditoriaService;
        this.reloj = reloj;
    }

    @Transactional
    public LatidoResponse procesarLatido(String tokenPlano, LatidoRequest request) {
        if (!StringUtils.hasText(tokenPlano)) {
            throw new AgenteNoAutorizadoException("Falta el token del agente.");
        }
        Computadora computadora = computadoraRepository.findByTokenAgenteHash(Tokens.hash(tokenPlano))
                .orElseThrow(() -> new AgenteNoAutorizadoException("Token de agente no válido."));

        Instant ahora = reloj.instant();
        computadora.setUltimoLatido(ahora);

        List<SesionDto> reportadas = request == null || request.sesiones() == null ? List.of() : request.sesiones();
        Map<String, SesionRdp> abiertas = sesionRepository.findByComputadora_IdAndFinEnIsNull(computadora.getId())
                .stream().collect(Collectors.toMap(SesionRdp::getIdSesionWindows, Function.identity(), (a, b) -> a));
        Set<String> reportadasIds = new HashSet<>();

        for (SesionDto dto : reportadas) {
            if (!StringUtils.hasText(dto.idSesionWindows())) {
                continue;
            }
            reportadasIds.add(dto.idSesionWindows());
            EstadoSesion estado = parseEstado(dto.estado());
            SesionRdp sesion = abiertas.get(dto.idSesionWindows());
            if (sesion == null) {
                Instant desde = dto.desde() != null ? dto.desde() : ahora;
                sesion = new SesionRdp(computadora, dto.idSesionWindows(), estado, desde);
            } else {
                sesion.setEstado(estado);
            }
            sesion.setUsuarioWindows(dto.usuarioWindows());
            sesion.setIpOrigen(dto.ipOrigen());
            sesion.setIdleSegundos(dto.idleSegundos() == null ? 0 : Math.max(0, dto.idleSegundos()));

            // Atribución (docs 8): la sesión muestra QUIÉN del portal está conectado AHORA. Se
            // SIGUE la IP de origen en vivo en cada latido, no se fija una sola vez: en PCs con
            // cuenta de Windows compartida la misma sesión (id_sesion_windows) persiste entre
            // desconexión/reconexión de personas distintas, así que congelar el primer usuario la
            // dejaría atribuida para siempre a quien entró primero. Se resuelve el ip_origen actual
            // a un usuario (1º lanzamiento CONECTAR canjeado con ese ip_helper; 2º IP de Tailscale
            // fija, V20) y se actualiza aunque ya tuviera valor. Si no resuelve a nadie (o la
            // sesión desconectada no reporta IP), se CONSERVA la atribución previa (no se borra).
            Long atribuido = resolverUsuarioPorIp(computadora.getId(), dto.ipOrigen());
            if (atribuido != null && !atribuido.equals(sesion.getUsuarioAtribuidoId())) {
                sesion.setUsuarioAtribuidoId(atribuido);
            }
            sesionRepository.save(sesion);
        }

        // Sesiones que ya no reporta el agente: se cerraron (logoff).
        for (SesionRdp abierta : abiertas.values()) {
            if (!reportadasIds.contains(abierta.getIdSesionWindows())) {
                abierta.setFinEn(ahora);
                long minutos = Duration.between(abierta.getDesde(), ahora).toMinutes();
                auditoriaService.finSesion(computadora.getId(),
                        "Fin de sesión " + abierta.getIdSesionWindows() + " en " + computadora.getNombre()
                                + " (duración " + minutos + " min)");
            }
        }

        // Órdenes pendientes para esta PC: se entregan ahora y quedan ENTREGADA.
        List<OrdenDto> ordenes = new ArrayList<>();
        for (OrdenAgente orden : ordenRepository
                .findByComputadora_IdAndEstadoOrderByCreadaEnAsc(computadora.getId(), EstadoOrden.PENDIENTE)) {
            orden.setEstado(EstadoOrden.ENTREGADA);
            orden.setEntregadaEn(ahora);
            ordenes.add(new OrdenDto(orden.getId(), orden.getTipo().name(), orden.getIdSesionObjetivo()));
        }

        return new LatidoResponse(true, reportadasIds.size(), ordenes);
    }

    /**
     * Resuelve la IP de origen reportada por el agente al usuario del portal que está conectado
     * desde ella, o null si no se puede determinar. Prioridad: (1) lanzamiento CONECTAR canjeado
     * de esta PC cuyo ip_helper coincide (señal explícita y más fuerte); (2) IP de Tailscale fija
     * asignada a un empleado activo (V20). Null si la IP viene vacía o no casa con nada.
     */
    private Long resolverUsuarioPorIp(Long computadoraId, String ipOrigen) {
        if (!StringUtils.hasText(ipOrigen)) {
            return null;
        }
        var lanzamiento = lanzamientoRepository
                .findFirstByComputadora_IdAndTipoAndEstadoAndIpHelperOrderByCanjeadoEnDesc(
                        computadoraId, TipoLanzamiento.CONECTAR, EstadoLanzamiento.CANJEADO, ipOrigen);
        if (lanzamiento.isPresent()) {
            return lanzamiento.get().getUsuario().getId();
        }
        return usuarioRepository.findByIpTailscaleAndActivoTrue(ipOrigen)
                .map(u -> u.getId())
                .orElse(null);
    }

    /** Acuse del agente tras ejecutar una orden. Autentica por el token por PC. */
    @Transactional
    public void registrarResultadoOrden(String tokenPlano, Long ordenId, boolean ok, String detalle) {
        if (!StringUtils.hasText(tokenPlano)) {
            throw new AgenteNoAutorizadoException("Falta el token del agente.");
        }
        Computadora computadora = computadoraRepository.findByTokenAgenteHash(Tokens.hash(tokenPlano))
                .orElseThrow(() -> new AgenteNoAutorizadoException("Token de agente no válido."));
        OrdenAgente orden = ordenRepository.findById(ordenId)
                .orElseThrow(() -> new ReglaNegocioException("La orden no existe."));
        if (!orden.getComputadora().getId().equals(computadora.getId())) {
            throw new AgenteNoAutorizadoException("La orden no pertenece a esta PC.");
        }
        orden.setEstado(ok ? EstadoOrden.EJECUTADA : EstadoOrden.FALLIDA);
        orden.setResueltaEn(reloj.instant());
        if (detalle != null) {
            orden.setDetalle(detalle.length() > 500 ? detalle.substring(0, 500) : detalle);
        }
    }

    private static EstadoSesion parseEstado(String estado) {
        if ("DESCONECTADA".equalsIgnoreCase(estado)) {
            return EstadoSesion.DESCONECTADA;
        }
        return EstadoSesion.ACTIVA;
    }
}
