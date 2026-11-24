package com.agentesocial.portalrdp.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByCorreo(String correo);

    /** Usuario activo con esta IP de Tailscale asignada (fallback de atribución de sesiones, V20). */
    Optional<Usuario> findByIpTailscaleAndActivoTrue(String ipTailscale);

    List<Usuario> findByActivoTrueOrderByNombreAsc();

    List<Usuario> findAllByOrderByNombreAsc();

    long countByDepartamento_Id(Long departamentoId);
}
