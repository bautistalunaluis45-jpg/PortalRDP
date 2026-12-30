package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.VerificacionNomina;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.VerificacionNominaRepository;

/**
 * Flujo del encargado sobre la nómina de un empleado en un periodo: marcar
 * "verificado" (revisado y confirmado) y luego "pagado". El pago requiere que la
 * nómina esté verificada; quitar la verificación cancela también el pago.
 */
@Service
public class VerificacionNominaService {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final VerificacionNominaRepository repository;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public VerificacionNominaService(VerificacionNominaRepository repository,
                                     PropiedadesAsistencia propiedades,
                                     Clock reloj) {
        this.repository = repository;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public EstadoNominaVista estado(Long empleadoId, LocalDate periodoInicio) {
        return repository.findByEmpleadoIdAndPeriodoInicio(empleadoId, periodoInicio)
                .map(this::aVista).orElse(EstadoNominaVista.VACIO);
    }

    @Transactional(readOnly = true)
    public Map<Long, EstadoNominaVista> estadosDePeriodo(LocalDate periodoInicio) {
        Map<Long, EstadoNominaVista> out = new HashMap<>();
        for (VerificacionNomina v : repository.findByPeriodoInicio(periodoInicio)) {
            out.put(v.getEmpleadoId(), aVista(v));
        }
        return out;
    }

    @Transactional
    public void verificar(Long empleadoId, LocalDate periodoInicio, boolean marcar, Long actorId) {
        VerificacionNomina v = cargar(empleadoId, periodoInicio);
        if (marcar) {
            v.verificar(reloj.instant(), actorId);
        } else {
            v.desverificar(); // también cancela el pago (lo requiere)
        }
        repository.save(v);
    }

    @Transactional
    public void pagar(Long empleadoId, LocalDate periodoInicio, boolean marcar, Long actorId) {
        VerificacionNomina v = cargar(empleadoId, periodoInicio);
        if (marcar) {
            if (!v.estaVerificado()) {
                throw new ReglaNegocioException("Verifica la nómina antes de marcarla como pagada.");
            }
            v.pagar(reloj.instant(), actorId);
        } else {
            v.despagar();
        }
        repository.save(v);
    }

    private VerificacionNomina cargar(Long empleadoId, LocalDate periodoInicio) {
        return repository.findByEmpleadoIdAndPeriodoInicio(empleadoId, periodoInicio)
                .orElseGet(() -> repository.save(new VerificacionNomina(empleadoId, periodoInicio)));
    }

    private EstadoNominaVista aVista(VerificacionNomina v) {
        ZoneId zona = ZoneId.of(propiedades.getZonaHorariaPorDefecto());
        return new EstadoNominaVista(
                v.estaVerificado(),
                v.estaVerificado() ? FECHA_HORA.format(v.getVerificadoEn().atZone(zona)) : null,
                v.estaPagado(),
                v.estaPagado() ? FECHA_HORA.format(v.getPagadoEn().atZone(zona)) : null);
    }
}
