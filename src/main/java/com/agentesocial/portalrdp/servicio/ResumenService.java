package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.AccesoTemporal;
import com.agentesocial.portalrdp.dominio.EstadoSesion;
import com.agentesocial.portalrdp.dominio.SesionRdp;
import com.agentesocial.portalrdp.infraestructura.PropiedadesEstado;
import com.agentesocial.portalrdp.repositorio.AccesoTemporalRepository;
import com.agentesocial.portalrdp.repositorio.SesionRdpRepository;
import com.agentesocial.portalrdp.repositorio.UsuarioRepository;

/**
 * Arma el panel "Resumen en vivo" (manager/admin) con datos reales del momento:
 * KPIs de computadoras, quién está conectado y quién está idle, PCs que requieren
 * atención y accesos temporales por vencer. No inventa: si no hay datos, van listas vacías.
 */
@Service
public class ResumenService {

    private final ComputadoraService computadoraService;
    private final SesionRdpRepository sesionRepository;
    private final AccesoTemporalRepository accesoRepository;
    private final PropiedadesEstado propiedadesEstado;
    private final Clock reloj;
    private final SesionActivaConsulta sesiones;

    public ResumenService(ComputadoraService computadoraService,
                          SesionRdpRepository sesionRepository,
                          AccesoTemporalRepository accesoRepository,
                          PropiedadesEstado propiedadesEstado,
                          Clock reloj,
                          UsuarioRepository usuarioRepository) {
        this.computadoraService = computadoraService;
        this.sesionRepository = sesionRepository;
        this.accesoRepository = accesoRepository;
        this.propiedadesEstado = propiedadesEstado;
        this.reloj = reloj;
        this.sesiones = new SesionActivaConsulta(sesionRepository, usuarioRepository);
    }

    /** Resumen global (admin y manager global). */
    @Transactional(readOnly = true)
    public ResumenVista enVivo() {
        return enVivo(null);
    }

    /**
     * Resumen en vivo. Si {@code departamentoNombre} es null, abarca todo (admin /
     * manager global); si trae un nombre, se acota a ese departamento (manager de depto).
     */
    @Transactional(readOnly = true)
    public ResumenVista enVivo(String departamentoNombre) {
        Instant ahora = reloj.instant();
        long umbralIdle = propiedadesEstado.getIdleTrasSegundos();
        boolean global = departamentoNombre == null;

        // Computadoras (acotadas al departamento si aplica).
        List<ComputadoraAdminVista> pcs = computadoraService.listar().stream()
                .filter(c -> global || departamentoNombre.equals(c.departamentoNombre()))
                .toList();

        int total;
        int libres;
        int ocupadas;
        int sinCon;
        if (global) {
            ComputadorasResumen r = computadoraService.resumen();
            total = (int) r.total();
            libres = (int) r.libres();
            ocupadas = (int) r.ocupadas();
            sinCon = (int) r.sinConexion();
        } else {
            List<ComputadoraAdminVista> activas = pcs.stream().filter(ComputadoraAdminVista::activa).toList();
            total = activas.size();
            libres = (int) activas.stream().filter(ComputadoraAdminVista::esLibre).count();
            ocupadas = (int) activas.stream().filter(ComputadoraAdminVista::esOcupada).count();
            sinCon = (int) activas.stream().filter(ComputadoraAdminVista::esSinConexion).count();
        }

        // Sesiones conectadas ahora (acotadas al departamento si aplica).
        List<ResumenVista.SesionEnVivo> enUso = new ArrayList<>();
        int idleCount = 0;
        for (SesionRdp s : sesionRepository.findByEstadoAndFinEnIsNullOrderByDesdeAsc(EstadoSesion.ACTIVA)) {
            String dep = s.getComputadora().getDepartamento() != null
                    ? s.getComputadora().getDepartamento().getNombre() : "—";
            if (!global && !departamentoNombre.equals(dep)) {
                continue;
            }
            boolean idle = s.getIdleSegundos() >= umbralIdle;
            if (idle) {
                idleCount++;
            }
            enUso.add(new ResumenVista.SesionEnVivo(
                    s.getComputadora().getNombre(), dep,
                    sesiones.nombreMostrado(s),
                    "hace " + duracion(Duration.between(s.getDesde(), ahora)),
                    idle ? duracion(Duration.ofSeconds(s.getIdleSegundos())) + " sin actividad" : "activo",
                    idle));
        }

        // PCs que requieren atención (ya acotadas en pcs).
        List<ResumenVista.PcAtencion> sinConexion = new ArrayList<>();
        List<ResumenVista.PcAtencion> sinCredencial = new ArrayList<>();
        for (ComputadoraAdminVista c : pcs) {
            if (!c.activa()) {
                continue;
            }
            if (c.esSinConexion()) {
                sinConexion.add(new ResumenVista.PcAtencion(c.nombre(), c.departamentoNombre(),
                        "Último reporte: " + c.ultimoLatidoTexto()));
            }
            if (!c.credencialConfigurada()) {
                sinCredencial.add(new ResumenVista.PcAtencion(c.nombre(), c.departamentoNombre(),
                        "Sin contraseña configurada"));
            }
        }

        // Accesos temporales vigentes (acotados al departamento si aplica) y los que vencen en 24 h.
        List<AccesoTemporal> vigentes = accesoRepository.vigentes(ahora).stream()
                .filter(a -> global || (a.getComputadora().getDepartamento() != null
                        && departamentoNombre.equals(a.getComputadora().getDepartamento().getNombre())))
                .toList();
        Instant limite = ahora.plus(Duration.ofHours(24));
        List<ResumenVista.AccesoPorVencer> porVencer = new ArrayList<>();
        for (AccesoTemporal a : vigentes) {
            if (a.getVenceEn() != null && !a.getVenceEn().isAfter(limite)) {
                porVencer.add(new ResumenVista.AccesoPorVencer(
                        a.getUsuario().getNombre(), a.getComputadora().getNombre(),
                        "vence en " + duracion(Duration.between(ahora, a.getVenceEn()))));
            }
        }

        return new ResumenVista(
                total, libres, ocupadas, sinCon,
                enUso, idleCount, sinConexion, sinCredencial, vigentes.size(), porVencer);
    }

    /** Formatea una duración como "Xh Ym" o "Nm" (o "<1m"). */
    private static String duracion(Duration d) {
        long min = Math.max(0, d.toMinutes());
        if (min < 1) {
            return "<1m";
        }
        if (min < 60) {
            return min + "m";
        }
        return (min / 60) + "h " + (min % 60) + "m";
    }
}
