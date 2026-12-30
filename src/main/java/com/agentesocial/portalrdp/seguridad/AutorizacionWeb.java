package com.agentesocial.portalrdp.seguridad;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;

import com.agentesocial.portalrdp.dominio.Modulo;
import com.agentesocial.portalrdp.dominio.NivelAcceso;

/**
 * Reglas de autorización de /web/** por autoridad de módulo. Las comparten la
 * cadena de producción (Google) y la de desarrollo (login simulado) para que no
 * diverjan. La autorización es por "MODULO:NIVEL", no por rol. Ver
 * docs/decisiones.md sección 3.
 */
public final class AutorizacionWeb {

    private static final String AR_EMP = Modulo.ACCESO_REMOTO.autoridad(NivelAcceso.EMPLEADO);
    private static final String AR_DEP = Modulo.ACCESO_REMOTO.autoridad(NivelAcceso.ADMIN_DEPTO);
    private static final String AR_GLO = Modulo.ACCESO_REMOTO.autoridad(NivelAcceso.ADMIN_GLOBAL);
    private static final String OTC_EMP = Modulo.ONTHECLOCK.autoridad(NivelAcceso.EMPLEADO);
    private static final String OTC_GLO = Modulo.ONTHECLOCK.autoridad(NivelAcceso.ADMIN_GLOBAL);
    private static final String PORTAL_DEP = Modulo.PORTAL.autoridad(NivelAcceso.ADMIN_DEPTO);
    private static final String PORTAL_GLO = Modulo.PORTAL.autoridad(NivelAcceso.ADMIN_GLOBAL);
    private static final String FIN_GLO = Modulo.FINANZAS.autoridad(NivelAcceso.ADMIN_GLOBAL);
    private static final String SUS_EMP = Modulo.SUSCRIPCIONES.autoridad(NivelAcceso.EMPLEADO);
    private static final String SUS_GLO = Modulo.SUSCRIPCIONES.autoridad(NivelAcceso.ADMIN_GLOBAL);

    private AutorizacionWeb() {
    }

    public static void configurar(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry reglas,
            String rutaLogin) {
        reglas
                .requestMatchers(rutaLogin, "/css/**", "/js/**", "/favicon.ico", "/error").permitAll()
                .requestMatchers("/descargas/**").permitAll()

                // --- Administración por módulo (las rutas específicas van antes del catch-all) ---
                // OnTheClock (asistencia, reportes, ubicación, nómina): solo admin GLOBAL.
                // La administración NO está acotada por departamento (roster, registros y
                // nómina abarcan toda la empresa), así que el nivel de departamento no aplica.
                .requestMatchers("/web/admin/asistencia/**", "/web/admin/reportes/**",
                        "/web/admin/ubicacion/**", "/web/admin/nomina/**",
                        "/web/admin/recompensas/**", "/web/admin/reglas/**",
                        "/web/admin/contactos/**").hasAuthority(OTC_GLO)
                // Finanzas (costos, analítica de mano de obra): solo admin GLOBAL.
                .requestMatchers("/web/finanzas/**").hasAnyAuthority(FIN_GLO, PORTAL_DEP, PORTAL_GLO)
                // Suscripciones: credenciales propias y revelado, accesibles al empleado con concesión.
                .requestMatchers("/web/suscripciones/mis-accesos", "/web/suscripciones/*/credencial")
                        .hasAnyAuthority(SUS_EMP, SUS_GLO, PORTAL_DEP, PORTAL_GLO)
                // Suscripciones: catálogo y administración, solo admin GLOBAL (o portal).
                .requestMatchers("/web/suscripciones/**").hasAnyAuthority(SUS_GLO, PORTAL_DEP, PORTAL_GLO)
                // Acceso remoto, administración GLOBAL (CRUD de computadoras y accesos temporales).
                // El admin de departamento opera (sin CRUD) por /web/manager/**.
                .requestMatchers("/web/admin/computadoras/**", "/web/admin/accesos-temporales/**")
                        .hasAuthority(AR_GLO)
                // Portal (usuarios, departamentos, auditoría) y cualquier otra /web/admin/**
                .requestMatchers("/web/admin/**").hasAnyAuthority(PORTAL_DEP, PORTAL_GLO)

                // --- Operación de acceso remoto (manager) y resumen en vivo ---
                .requestMatchers("/web/manager/**", "/web/resumen").hasAnyAuthority(AR_DEP, AR_GLO)

                // --- Funciones de empleado por módulo ---
                .requestMatchers("/web/mis-computadoras/**", "/web/preferencias/**", "/web/helper/descargar")
                        .hasAuthority(AR_EMP)
                .requestMatchers("/web/asistencia/**", "/web/reportes/**", "/web/llegadas/**",
                        "/web/recompensas/**", "/web/mis-estadisticas/**").hasAuthority(OTC_EMP)

                // Inicio, ayuda y todo lo demás: basta estar autenticado.
                .anyRequest().authenticated();
    }
}
