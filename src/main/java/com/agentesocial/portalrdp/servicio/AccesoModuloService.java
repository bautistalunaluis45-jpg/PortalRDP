package com.agentesocial.portalrdp.servicio;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agentesocial.portalrdp.dominio.AccesoModulo;
import com.agentesocial.portalrdp.dominio.Modulo;
import com.agentesocial.portalrdp.dominio.NivelAcceso;
import com.agentesocial.portalrdp.dominio.Usuario;
import com.agentesocial.portalrdp.repositorio.AccesoModuloRepository;

/**
 * Concesiones de acceso por módulo y nivel de un usuario. Es la fuente de verdad
 * de qué puede hacer cada quien; de aquí salen las autoridades de Spring Security
 * ("MODULO:NIVEL"). No llama a otros servicios de negocio. Ver docs/decisiones.md
 * sección 3.
 */
@Service
public class AccesoModuloService {

    private final AccesoModuloRepository repositorio;

    public AccesoModuloService(AccesoModuloRepository repositorio) {
        this.repositorio = repositorio;
    }

    /** Autoridades "MODULO:NIVEL" del usuario (lo que se guarda en la sesión de seguridad). */
    @Transactional(readOnly = true)
    public Set<String> autoridadesDe(Long usuarioId) {
        Set<String> autoridades = new TreeSet<>();
        for (AccesoModulo a : repositorio.findByUsuarioId(usuarioId)) {
            autoridades.add(a.getModulo().autoridad(a.getNivel()));
        }
        return autoridades;
    }

    /** Autoridades "MODULO:NIVEL" de todos los usuarios, agrupadas por id de usuario. */
    @Transactional(readOnly = true)
    public Map<Long, Set<String>> autoridadesPorUsuario() {
        Map<Long, Set<String>> porUsuario = new HashMap<>();
        for (AccesoModulo a : repositorio.findAll()) {
            porUsuario.computeIfAbsent(a.getUsuario().getId(), k -> new TreeSet<>())
                    .add(a.getModulo().autoridad(a.getNivel()));
        }
        return porUsuario;
    }

    /** Cuántos usuarios tienen alguna concesión sobre el módulo (p. ej. admins del portal). */
    @Transactional(readOnly = true)
    public long contarUsuariosConModulo(Modulo modulo) {
        return repositorio.contarUsuariosConModulo(modulo);
    }

    /**
     * Reemplaza TODAS las concesiones del usuario por la selección dada (cadenas
     * "MODULO:NIVEL" tal como llegan de la grilla). Ignora valores inválidos o no
     * admitidos por el módulo. Idempotente respecto al resultado final.
     */
    @Transactional
    public void reemplazar(Usuario usuario, Collection<String> seleccion) {
        repositorio.deleteByUsuario_Id(usuario.getId());
        // Aplicar el borrado ANTES de insertar: Hibernate ordena los INSERT antes de los
        // DELETE dentro de un mismo flush, y al reinsertar un par ya existente chocaría con
        // la constraint uq_acceso_modulo. El flush fuerza que el DELETE llegue primero.
        repositorio.flush();
        // Deduplicar por (modulo, nivel) ya parseado, no por cadena, por si la grilla envía
        // el mismo par con distinto formato.
        Set<ParAcceso> pares = new LinkedHashSet<>();
        if (seleccion != null) {
            for (String cadena : seleccion) {
                ParAcceso par = parsear(cadena);
                if (par != null) {
                    pares.add(par);
                }
            }
        }
        for (ParAcceso par : pares) {
            repositorio.save(new AccesoModulo(usuario, par.modulo(), par.nivel()));
        }
    }

    /** Convierte "MODULO:NIVEL" a par validado, o null si es inválido o el módulo no admite el nivel. */
    private ParAcceso parsear(String cadena) {
        if (cadena == null) {
            return null;
        }
        int sep = cadena.indexOf(':');
        if (sep <= 0 || sep == cadena.length() - 1) {
            return null;
        }
        try {
            Modulo modulo = Modulo.valueOf(cadena.substring(0, sep).trim());
            NivelAcceso nivel = NivelAcceso.valueOf(cadena.substring(sep + 1).trim());
            return modulo.admite(nivel) ? new ParAcceso(modulo, nivel) : null;
        } catch (IllegalArgumentException invalido) {
            return null;
        }
    }

    private record ParAcceso(Modulo modulo, NivelAcceso nivel) {
    }
}
