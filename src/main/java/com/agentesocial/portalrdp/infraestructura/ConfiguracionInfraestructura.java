package com.agentesocial.portalrdp.infraestructura;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Beans de infraestructura. El reloj es inyectable para poder fijarlo en las pruebas. */
@Configuration
public class ConfiguracionInfraestructura {

    /**
     * Reloj del portal. Todo el sistema opera en esta zona horaria (por defecto
     * America/Denver = Salt Lake City, Utah). Configurable con portal.zona-horaria.
     */
    @Bean
    public Clock reloj(@Value("${portal.zona-horaria:America/Denver}") String zonaHoraria) {
        return Clock.system(ZoneId.of(zonaHoraria));
    }
}
