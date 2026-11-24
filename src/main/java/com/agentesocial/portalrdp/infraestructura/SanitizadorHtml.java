package com.agentesocial.portalrdp.infraestructura;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

/**
 * Sanea el HTML que escriben los empleados en el editor enriquecido de los reportes.
 * Solo deja etiquetas de formato (negrita, cursiva, subrayado, listas, encabezados)
 * y NINGÚN atributo, por lo que elimina scripts, estilos y manejadores de eventos.
 */
@Component
public class SanitizadorHtml {

    private static final Safelist FORMATO = new Safelist()
            .addTags("b", "strong", "i", "em", "u", "br", "p", "div",
                    "ul", "ol", "li", "h1", "h2", "h3", "h4", "span");

    /** Devuelve el HTML saneado (solo etiquetas de formato permitidas). */
    public String limpiar(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return Jsoup.clean(html, FORMATO);
    }

    /** Texto plano del HTML (para resúmenes, CSV y validar que no esté vacío). */
    public String texto(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return Jsoup.parse(html).text();
    }
}
