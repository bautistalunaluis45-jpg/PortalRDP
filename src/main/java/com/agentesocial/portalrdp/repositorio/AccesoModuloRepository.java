package com.agentesocial.portalrdp.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.agentesocial.portalrdp.dominio.AccesoModulo;
import com.agentesocial.portalrdp.dominio.Modulo;

public interface AccesoModuloRepository extends JpaRepository<AccesoModulo, Long> {

    @Query("select a from AccesoModulo a where a.usuario.id = :usuarioId")
    List<AccesoModulo> findByUsuarioId(Long usuarioId);

    @Query("select count(distinct a.usuario.id) from AccesoModulo a where a.modulo = :modulo")
    long contarUsuariosConModulo(Modulo modulo);

    void deleteByUsuario_Id(Long usuarioId);
}
