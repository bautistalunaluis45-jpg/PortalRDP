package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.RegistroLlegada;
import com.agentesocial.portalrdp.dominio.SitioTrabajo;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.RegistroLlegadaRepository;
import com.agentesocial.portalrdp.repositorio.SitioTrabajoRepository;

/**
 * Registros de llegada (check-ins) del empleado: marcar la llegada con su
 * ubicacion y ver sus llegadas recientes. Si la empresa lo exige, la llegada
 * debe caer dentro de una zona de trabajo.
 */
@Service
public class CheckinService {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int MAX_MIAS = 30;

    private final EmpleadoService empleadoService;
    private final SitioTrabajoRepository sitioRepository;
    private final RegistroLlegadaRepository llegadaRepository;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public CheckinService(EmpleadoService empleadoService,
                          SitioTrabajoRepository sitioRepository,
                          RegistroLlegadaRepository llegadaRepository,
                          PropiedadesAsistencia propiedades,
                          Clock reloj) {
        this.empleadoService = empleadoService;
        this.sitioRepository = sitioRepository;
        this.llegadaRepository = llegadaRepository;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @Transactional
    public LlegadasVista panel(Long usuarioId) {
        Empleado empleado = empleadoService.obtener(usuarioId);
        ZoneId zona = ZoneId.of(empleado.getZonaHoraria());
        List<String> zonas = sitioRepository.findByActivoTrueOrderByNombreAsc().stream()
                .map(SitioTrabajo::getNombre).toList();
        List<LlegadaVista> mias = llegadaRepository
                .findByEmpleado_IdOrderByLlegadaEnDesc(empleado.getId(), PageRequest.of(0, MAX_MIAS))
                .stream().map(r -> toVista(r, zona)).toList();
        return new LlegadasVista(propiedades.isPermitirCheckins(), propiedades.isExigirSitioEnLlegada(), zonas, mias);
    }

    @Transactional
    public void registrar(Long usuarioId, Double latitud, Double longitud, Integer precision, String nota) {
        if (!propiedades.isPermitirCheckins()) {
            throw new ReglaNegocioException("Los registros de llegada están desactivados.");
        }
        if (latitud == null || longitud == null) {
            throw new ReglaNegocioException("No se pudo obtener tu ubicación. Activa el GPS e inténtalo de nuevo.");
        }
        if (latitud < -90 || latitud > 90 || longitud < -180 || longitud > 180) {
            throw new ReglaNegocioException("Coordenadas no válidas.");
        }
        Empleado empleado = empleadoService.obtener(usuarioId);
        ZoneId zona = ZoneId.of(empleado.getZonaHoraria());

        SitioTrabajo contenedora = null;
        double distContenedora = Double.MAX_VALUE;
        SitioTrabajo cercana = null;
        double distCercana = Double.MAX_VALUE;
        for (SitioTrabajo s : sitioRepository.findByActivoTrueOrderByNombreAsc()) {
            double d = Geo.distanciaMetros(latitud, longitud, s.getLatitud(), s.getLongitud());
            if (d < distCercana) {
                distCercana = d;
                cercana = s;
            }
            if (d <= s.getRadioM() && d < distContenedora) {
                distContenedora = d;
                contenedora = s;
            }
        }

        if (propiedades.isExigirSitioEnLlegada() && contenedora == null) {
            throw new ReglaNegocioException("Debes estar dentro de una zona de trabajo para registrar la llegada.");
        }

        Instant ahora = reloj.instant();
        LocalDate fechaLaboral = LocalDate.ofInstant(ahora, zona);
        RegistroLlegada llegada = new RegistroLlegada(empleado, ahora, fechaLaboral, latitud, longitud, precision);
        if (contenedora != null) {
            llegada.ubicarEn(contenedora.getId(), contenedora.getNombre(), (int) Math.round(distContenedora));
        } else if (cercana != null) {
            llegada.ubicarEn(null, "Fuera de zona", (int) Math.round(distCercana));
        } else {
            llegada.ubicarEn(null, "Sin zonas definidas", null);
        }
        if (nota != null && !nota.isBlank()) {
            llegada.setNota(nota.strip());
        }
        llegadaRepository.save(llegada);
    }

    private LlegadaVista toVista(RegistroLlegada r, ZoneId zona) {
        return new LlegadaVista(
                FECHA_HORA.format(r.getLlegadaEn().atZone(zona)),
                r.getZonaNombre() != null ? r.getZonaNombre() : "—",
                r.getDistanciaM() != null ? r.getDistanciaM() + " m" : "—",
                r.getNota(),
                mapsUrl(r.getLatitud(), r.getLongitud()),
                r.getSitioId() != null);
    }

    static String mapsUrl(double lat, double lon) {
        return "https://maps.google.com/?q=" + lat + "," + lon;
    }
}
