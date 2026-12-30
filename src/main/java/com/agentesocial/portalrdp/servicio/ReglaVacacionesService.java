package com.agentesocial.portalrdp.servicio;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.AmbitoRegla;
import com.agentesocial.portalrdp.dominio.Departamento;
import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.EsquemaVacaciones;
import com.agentesocial.portalrdp.dominio.ReglaVacaciones;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.repositorio.DepartamentoRepository;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.ReglaVacacionesRepository;

/**
 * Sección de Reglas de vacaciones: define, por departamento y por persona, el
 * esquema (acumulación por horas o asignación fija de días/año) que sobrescribe el
 * global. La resolución efectiva la hace {@link RecompensaService#reglaEfectiva}.
 */
@Service
public class ReglaVacacionesService {

    private final ReglaVacacionesRepository reglaRepository;
    private final DepartamentoRepository departamentoRepository;
    private final EmpleadoRepository empleadoRepository;
    private final RecompensaService recompensaService;

    public ReglaVacacionesService(ReglaVacacionesRepository reglaRepository,
                                  DepartamentoRepository departamentoRepository,
                                  EmpleadoRepository empleadoRepository,
                                  RecompensaService recompensaService) {
        this.reglaRepository = reglaRepository;
        this.departamentoRepository = departamentoRepository;
        this.empleadoRepository = empleadoRepository;
        this.recompensaService = recompensaService;
    }

    @Transactional(readOnly = true)
    public ReglasVacacionesVista vista() {
        Map<Long, ReglaVacaciones> porDepto = new HashMap<>();
        for (ReglaVacaciones r : reglaRepository.findByAmbito(AmbitoRegla.DEPARTAMENTO)) {
            porDepto.put(r.getReferenciaId(), r);
        }
        List<ReglasVacacionesVista.ReglaDeptoVista> deptos = new ArrayList<>();
        for (Departamento d : departamentoRepository.findAll()) {
            ReglaVacaciones r = porDepto.get(d.getId());
            deptos.add(new ReglasVacacionesVista.ReglaDeptoVista(
                    d.getId(), d.getNombre(),
                    r == null ? "" : r.getEsquema().name(),
                    r != null && r.getEsquema() == EsquemaVacaciones.ACUMULACION
                            ? horasTexto(r.getCentesimasPorCredito()) : "",
                    r != null && r.getEsquema() == EsquemaVacaciones.ASIGNACION_FIJA ? r.getDiasPorAnio() : null,
                    r == null ? "Hereda el global" : textoRegla(r)));
        }

        Map<Long, String> nombreUsuario = new HashMap<>();
        List<ReglasVacacionesVista.PersonaRefVista> personas = new ArrayList<>();
        for (Empleado e : empleadoRepository.listarConUsuario()) {
            Usuario u = e.getUsuario();
            nombreUsuario.put(u.getId(), u.getNombre());
            personas.add(new ReglasVacacionesVista.PersonaRefVista(u.getId(), u.getNombre(),
                    u.getDepartamento() != null ? u.getDepartamento().getNombre() : "—"));
        }
        List<ReglasVacacionesVista.ReglaUsuarioVista> overrides = new ArrayList<>();
        for (ReglaVacaciones r : reglaRepository.findByAmbito(AmbitoRegla.USUARIO)) {
            overrides.add(new ReglasVacacionesVista.ReglaUsuarioVista(
                    r.getId(), nombreUsuario.getOrDefault(r.getReferenciaId(), "Usuario #" + r.getReferenciaId()),
                    textoRegla(r)));
        }

        return new ReglasVacacionesVista(recompensaService.configVista().horasPorCredito() + " h por 1 h de vacaciones (acumulación)",
                deptos, overrides, personas);
    }

    @Transactional
    public void guardarDepartamento(Long departamentoId, String esquema, String horas, String dias, Long actorId) {
        if (departamentoId == null) {
            throw new ReglaNegocioException("Departamento no indicado.");
        }
        guardar(AmbitoRegla.DEPARTAMENTO, departamentoId, esquema, horas, dias, actorId);
    }

    @Transactional
    public void guardarUsuario(Long usuarioId, String esquema, String horas, String dias, Long actorId) {
        if (usuarioId == null) {
            throw new ReglaNegocioException("Persona no indicada.");
        }
        guardar(AmbitoRegla.USUARIO, usuarioId, esquema, horas, dias, actorId);
    }

    @Transactional
    public void eliminar(Long reglaId) {
        reglaRepository.deleteById(reglaId);
    }

    // --- internos ---

    private void guardar(AmbitoRegla ambito, Long referenciaId, String esquema, String horas, String dias, Long actorId) {
        // Vacío / "GLOBAL" = heredar: se borra el override si existía.
        if (esquema == null || esquema.isBlank() || "GLOBAL".equals(esquema)) {
            reglaRepository.findByAmbitoAndReferenciaId(ambito, referenciaId)
                    .ifPresent(r -> reglaRepository.deleteById(r.getId()));
            return;
        }
        ReglaVacaciones r = reglaRepository.findByAmbitoAndReferenciaId(ambito, referenciaId)
                .orElseGet(() -> new ReglaVacaciones(ambito, referenciaId));
        if ("ACUMULACION".equals(esquema)) {
            r.comoAcumulacion(horasPositivasACentesimas(horas), actorId);
        } else if ("ASIGNACION_FIJA".equals(esquema)) {
            r.comoAsignacionFija(diasPositivos(dias), actorId);
        } else {
            throw new ReglaNegocioException("Esquema no válido.");
        }
        reglaRepository.save(r);
    }

    private static String textoRegla(ReglaVacaciones r) {
        if (r.getEsquema() == EsquemaVacaciones.ASIGNACION_FIJA) {
            return r.getDiasPorAnio() + " días/año (asignación fija)";
        }
        return "1 h cada " + horasTexto(r.getCentesimasPorCredito()) + " h trabajadas (acumulación)";
    }

    private static int horasPositivasACentesimas(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new ReglaNegocioException("Indica las horas por cada hora de vacaciones.");
        }
        try {
            int c = (int) Math.round(Double.parseDouble(texto.strip().replace(',', '.')) * 100.0);
            if (c <= 0) {
                throw new ReglaNegocioException("Las horas deben ser mayores que cero.");
            }
            return c;
        } catch (NumberFormatException e) {
            throw new ReglaNegocioException("Las horas no son válidas.");
        }
    }

    private static int diasPositivos(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new ReglaNegocioException("Indica los días al año.");
        }
        try {
            int d = Integer.parseInt(texto.strip());
            if (d <= 0) {
                throw new ReglaNegocioException("Los días deben ser mayores que cero.");
            }
            return d;
        } catch (NumberFormatException e) {
            throw new ReglaNegocioException("Los días no son válidos.");
        }
    }

    private static String horasTexto(Integer centesimas) {
        if (centesimas == null) {
            return "0";
        }
        double horas = centesimas / 100.0;
        if (horas == Math.rint(horas)) {
            return String.valueOf((long) horas);
        }
        return String.format(Locale.US, "%.2f", horas);
    }
}
