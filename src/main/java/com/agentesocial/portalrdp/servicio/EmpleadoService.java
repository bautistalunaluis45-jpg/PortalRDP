package com.agentesocial.portalrdp.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.Empleado;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.excepcion.ReglaNegocioException;
import com.agentesocial.portalrdp.infraestructura.PropiedadesAsistencia;
import com.agentesocial.portalrdp.repositorio.EmpleadoRepository;
import com.agentesocial.portalrdp.repositorio.UsuarioRepository;

/**
 * Perfil de empleado de un usuario del portal. Lo provisiona de forma perezosa
 * la primera vez que el usuario interactua con un modulo de empleado (asistencia,
 * reportes, etc.), para no exigir un alta previa.
 */
@Service
public class EmpleadoService {

    private final EmpleadoRepository empleadoRepository;
    private final UsuarioRepository usuarioRepository;
    private final PropiedadesAsistencia propiedades;
    private final Clock reloj;

    public EmpleadoService(EmpleadoRepository empleadoRepository,
                           UsuarioRepository usuarioRepository,
                           PropiedadesAsistencia propiedades,
                           Clock reloj) {
        this.empleadoRepository = empleadoRepository;
        this.usuarioRepository = usuarioRepository;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    /** Devuelve el perfil de empleado del usuario, creandolo si es su primera vez. */
    @Transactional
    public Empleado obtener(Long usuarioId) {
        return empleadoRepository.findByUsuario_Id(usuarioId).orElseGet(() -> {
            Usuario usuario = usuarioRepository.findById(usuarioId)
                    .orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado."));
            ZoneId zona = ZoneId.of(propiedades.getZonaHorariaPorDefecto());
            Empleado nuevo = new Empleado(usuario, propiedades.getZonaHorariaPorDefecto(),
                    LocalDate.ofInstant(reloj.instant(), zona));
            if (propiedades.getLimiteDiarioMinPorDefecto() > 0) {
                nuevo.setLimiteDiarioMin(propiedades.getLimiteDiarioMinPorDefecto());
            }
            return empleadoRepository.save(nuevo);
        });
    }
}
