package com.agentesocial.portalrdp.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agentesocial.portalrdp.dominio.ConfiguracionRecompensa;

/** Acceso a la fila unica de configuracion de recompensas (id = 1). */
public interface ConfiguracionRecompensaRepository extends JpaRepository<ConfiguracionRecompensa, Long> {
}
