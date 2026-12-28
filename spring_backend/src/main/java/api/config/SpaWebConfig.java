package api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

/**
 * Sirve el SPA Angular bajo {@code /app/} y resuelve rutas profundas al
 * {@code index.html}.
 *
 * <p>El build se copia en {@code classpath:/static/app/} con {@code <base
 * href="/app/">}. Los activos con extensión (.js, .css, .woff2, .ico, etc.)
 * se sirven del directorio; las rutas del SPA (sin extensión) se reenvían a
 * {@code /app/index.html} para que un refresco en {@code /app/pacientes} no
 * dé 404. La API sigue en {@code /api/**} y queda protegida por Spring
 * Security; esta configuración solo toca la parte estática del SPA.
 */
@Configuration
public class SpaWebConfig implements WebMvcConfigurer {

    private static final String INDEX = "classpath:/static/app/index.html";

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Resource indexHtml = new ClassPathResource(INDEX);
        registry.addResourceHandler("/app", "/app/**")
                .addResourceLocations("classpath:/static/app/")
                .resourceChain(true)
                .addResolver(new SpaPathResourceResolver(indexHtml));
    }

    /**
     * Resuelve activos normales y, si la ruta no existe y no tiene extensión,
     * devuelve el index del SPA para que el router de Angular lo maneje.
     */
    private static final class SpaPathResourceResolver extends PathResourceResolver {

        private final Resource indexHtml;

        private SpaPathResourceResolver(Resource indexHtml) {
            this.indexHtml = indexHtml;
        }

        @Override
        protected Resource getResource(String path, Resource requestResource) throws IOException {
            Resource resource = super.getResource(path, requestResource);
            if (resource != null && resource.exists()) {
                return resource;
            }
            // Activo existente: se devuelve arriba. Ruta del SPA (sin extensión): index.
            // Activo con extensión inexistente: null (404).
            return tieneExtension(path) ? null : indexHtml;
        }

        private static boolean tieneExtension(String path) {
            int slash = path.lastIndexOf('/');
            int dot = path.lastIndexOf('.');
            return dot > slash;
        }
    }
}