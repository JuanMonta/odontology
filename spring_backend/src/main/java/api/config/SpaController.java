package api.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Acepta la raíz del SPA ({@code /app} y {@code /app/}) y reenvía al
 * {@code index.html} que sirve el recurso estático; así el base href y los
 * activos quedan en {@code /app/} sin depender de que el handler de recursos
 * resuelva el directorio.
 */
@Controller
public class SpaController {

    @GetMapping({"/app", "/app/"})
    public String index() {
        return "forward:/app/index.html";
    }
}