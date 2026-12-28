package com.agentesocial.portalrdp.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

class ErroresWebAdviceTest {

    private final ErroresWebAdvice advice = new ErroresWebAdvice();

    @Test
    void redirigeAlRefererComoRutaRelativaConQuery() {
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        peticion.addHeader("Referer", "https://vantage.healthcarepi.com/web/asistencia?periodo=2026-12-21");
        RedirectAttributes flash = new RedirectAttributesModelMap();

        String destino = advice.conflictoDeDatos(peticion, flash);

        // Solo path + query: nunca el host, aunque el Referer sea una URL absoluta.
        assertThat(destino).isEqualTo("redirect:/web/asistencia?periodo=2026-12-21");
        assertThat(flash.getFlashAttributes()).containsKey("error");
    }

    @Test
    void sinRefererVaAlInicio() {
        String destino = advice.conflictoDeDatos(new MockHttpServletRequest(), new RedirectAttributesModelMap());
        assertThat(destino).isEqualTo("redirect:/");
    }

    @Test
    void refererSinRutaValidaVaAlInicio() {
        // URL sin path absoluto: no se usa como destino (evita redirección abierta).
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        peticion.addHeader("Referer", "https://evil.example.com");
        RedirectAttributes flash = new RedirectAttributesModelMap();

        assertThat(advice.conflictoDeDatos(peticion, flash)).isEqualTo("redirect:/");
    }
}
