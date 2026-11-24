package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.RegistroLlegada;
import com.agentesocial.portalrdp.dominio.SitioTrabajo;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.repositorio.RegistroLlegadaRepository;
import com.agentesocial.portalrdp.repositorio.SitioTrabajoRepository;

import jakarta.persistence.criteria.Predicate;

/**
 * Administracion de ubicacion (fase D): gestion de zonas de trabajo (geocercas)
 * y consulta/anulacion de registros de llegada.
 */
@Service
public class UbicacionAdminService {

    public static final int TOPE_LLEGADAS = 200;
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final SitioTrabajoRepository sitioRepository;
    private final RegistroLlegadaRepository llegadaRepository;
    private final AuditoriaService auditoriaService;
    private final Clock reloj;

    public UbicacionAdminService(SitioTrabajoRepository sitioRepository,
                                 RegistroLlegadaRepository llegadaRepository,
                                 AuditoriaService auditoriaService,
                                 Clock reloj) {
        this.sitioRepository = sitioRepository;
        this.llegadaRepository = llegadaRepository;
        this.auditoriaService = auditoriaService;
        this.reloj = reloj;
    }

    // --- Zonas ---

    @Transactional(readOnly = true)
    public List<SitioVista> listarSitios() {
        return sitioRepository.findAllByOrderByNombreAsc().stream()
                .map(s -> new SitioVista(s.getId(), s.getNombre(), s.getLatitud(), s.getLongitud(),
                        s.getRadioM(), s.isActivo()))
                .toList();
    }

    @Transactional
    public void crearSitio(String nombre, Double latitud, Double longitud, Integer radioM) {
        validar(nombre, latitud, longitud, radioM);
        sitioRepository.save(new SitioTrabajo(nombre.strip(), latitud, longitud, radioM));
    }

    @Transactional
    public void actualizarSitio(Long id, String nombre, Double latitud, Double longitud, Integer radioM, boolean activo) {
        SitioTrabajo s = sitioRepository.findById(id)
                .orElseThrow(() -> new ReglaNegocioException("Zona no encontrada."));
        validar(nombre, latitud, longitud, radioM);
        s.setNombre(nombre.strip());
        s.setLatitud(latitud);
        s.setLongitud(longitud);
        s.setRadioM(radioM);
        s.setActivo(activo);
        sitioRepository.save(s);
    }

    // --- Llegadas ---

    @Transactional(readOnly = true)
    public List<LlegadaAdminVista> listarLlegadas(FiltroRegistros filtro) {
        Pageable tope = PageRequest.of(0, TOPE_LLEGADAS, Sort.by(Sort.Direction.DESC, "llegadaEn"));
        List<LlegadaAdminVista> filas = new ArrayList<>();
        for (RegistroLlegada r : llegadaRepository.findAll(spec(filtro), tope).getContent()) {
            ZoneId zona = ZoneId.of(r.getEmpleado().getZonaHoraria());
            filas.add(new LlegadaAdminVista(
                    r.getId(),
                    r.getEmpleado().getUsuario().getNombre(),
                    FECHA_HORA.format(r.getLlegadaEn().atZone(zona)),
                    r.getZonaNombre() != null ? r.getZonaNombre() : "—",
                    r.getDistanciaM() != null ? r.getDistanciaM() + " m" : "—",
                    r.getNota(),
                    CheckinService.mapsUrl(r.getLatitud(), r.getLongitud()),
                    r.getSitioId() != null,
                    r.estaAnulado()));
        }
        return filas;
    }

    @Transactional
    public void anularLlegada(Long id, String motivo, Long actorId, String actorCorreo) {
        RegistroLlegada r = llegadaRepository.findById(id)
                .orElseThrow(() -> new ReglaNegocioException("Llegada no encontrada."));
        if (r.estaAnulado()) {
            throw new ReglaNegocioException("La llegada ya está anulada.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new ReglaNegocioException("El motivo es obligatorio.");
        }
        r.anular(reloj.instant(), actorId, motivo.strip());
        llegadaRepository.save(r);
        auditoriaService.asistenciaLlegadaAnulada(actorId, actorCorreo, r.getEmpleado().getUsuario().getId(),
                "Anulación de llegada #" + r.getId() + ". Motivo: " + motivo.strip());
    }

    // --- Internos ---

    private Specification<RegistroLlegada> spec(FiltroRegistros f) {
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

    private static void validar(String nombre, Double latitud, Double longitud, Integer radioM) {
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("El nombre de la zona es obligatorio.");
        }
        if (latitud == null || longitud == null || latitud < -90 || latitud > 90
                || longitud < -180 || longitud > 180) {
            throw new ReglaNegocioException("Coordenadas no válidas.");
        }
        if (radioM == null || radioM <= 0) {
            throw new ReglaNegocioException("El radio debe ser mayor que cero.");
        }
    }
}
