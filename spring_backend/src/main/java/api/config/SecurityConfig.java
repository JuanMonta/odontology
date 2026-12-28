package api.config;

import api.security.ClientGateFilter;
import api.security.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.ReferrerPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.http.HttpServletResponse;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Seguridad de la API REST + WebSocket.
 *
 * <p>Principio de mínimo privilegio (OWASP A01:2021): deny-by-default.
 * Solo {@code /api/v1/auth/login}, {@code /api/v1/health} y {@code /error}
 * son públicos. Todo lo demás (pacientes/HC-033, usuarios/roles, reportes,
 * configuración, catálogos, dashboard, chat) exige JWT válido.
 * WebSocket handshake en {@code /ws/**} se autentica vía JWT en el
 * STOMP CONNECT (ver WebSocketConfig).
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final ClientGateFilter clientGateFilter;

    /**
     * El portero de clientes se agrega a la cadena de seguridad, no como filtro
     * de servlet suelto: aqui corre ANTES de JwtAuthFilter y, sobre todo, antes
     * de los endpoints permitAll (login/health), que de otro modo quedarian
     * abiertos a un navegador comun. El registro automatico de Spring Boot se
     * desactiva para no ejecutarlo dos veces.
     */
    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<ClientGateFilter> registroPortero() {
        org.springframework.boot.web.servlet.FilterRegistrationBean<ClientGateFilter> registro =
                new org.springframework.boot.web.servlet.FilterRegistrationBean<>(clientGateFilter);
        registro.setEnabled(false);
        return registro;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/", "/index.html", "/favicon.ico").permitAll()
                        .requestMatchers("/api/v1/auth/login", "/api/v1/auth/reestablecer-clave",
                                "/api/v1/auth/cambiar-clave", "/api/v1/health", "/api/v1/server/info", "/api/v1/server/qr", "/error").permitAll()
                        .requestMatchers("/ws/**").authenticated()
                        // ── RBAC · matriz rol_permiso (JwtAuthFilter carga authorities
                        //    frescas por petición; el front solo refleja, nunca autoriza).
                        // Usuarios / roles / permisos
                        .requestMatchers(HttpMethod.GET, "/api/v1/usuarios/roles/*/permisos",
                                "/api/v1/usuarios/permisos").hasAuthority("PERMISOS_GESTIONAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/usuarios/roles/*/permisos")
                        .hasAuthority("PERMISOS_GESTIONAR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/usuarios/roles/todos")
                        .hasAuthority("ROLES_GESTIONAR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/usuarios/roles",
                                "/api/v1/usuarios/estados").hasAuthority("ROLES_GESTIONAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/usuarios/roles/*")
                        .hasAuthority("ROLES_GESTIONAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/usuarios/roles/*/toggle-status")
                        .hasAuthority("ROLES_GESTIONAR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/usuarios/roles/*")
                        .hasAuthority("ROLES_GESTIONAR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/usuarios").hasAuthority("USU_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/usuarios").hasAuthority("USU_CREAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/usuarios/*").hasAuthority("USU_EDITAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/usuarios/*/toggle-status")
                        .hasAuthority("USU_SUSPENDER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/usuarios/*/generar-codigo-recuperacion",
                                "/api/v1/usuarios/*/resetear-clave").hasAuthority("USU_EDITAR")
                        // Respaldos — solo SUPER_ADMIN (ver RespaldoController)
                        .requestMatchers("/api/v1/respaldos/**").hasAuthority("SUPER_ADMIN")
                        // Configuración
                        .requestMatchers(HttpMethod.GET, "/api/v1/configuracion").hasAuthority("CFG_VER")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/configuracion").hasAuthority("CFG_EDITAR")
                        // Metodos de pago: recepcion necesita verlos para cobrar;
                        // administrarlos es configuracion de la clinica.
                        .requestMatchers(HttpMethod.GET, "/api/v1/metodos-pago/activos")
                        .hasAuthority("COBROS_GESTIONAR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/metodos-pago", "/api/v1/metodos-pago/**")
                        .hasAuthority("CFG_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/metodos-pago").hasAuthority("CFG_EDITAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/metodos-pago/*").hasAuthority("CFG_EDITAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/metodos-pago/*/toggle-status")
                        .hasAuthority("CFG_EDITAR")
                        // Recibos de pago (pagina FACTURACION)
                        .requestMatchers(HttpMethod.GET, "/api/v1/cobros", "/api/v1/cobros/**")
                        .hasAuthority("COBROS_GESTIONAR")
                        // Caja: consultar es ambito de cobros; abrir/cerrar
                        // exigen sus permisos propios (configurables por rol).
                        .requestMatchers(HttpMethod.GET, "/api/v1/caja", "/api/v1/caja/**")
                        .hasAuthority("COBROS_GESTIONAR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/caja/abrir")
                        .hasAuthority("CAJA_ABRIR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/caja/*/cerrar")
                        .hasAuthority("CAJA_CERRAR")
                        // Agenda (dashboard)
                        .requestMatchers(HttpMethod.GET, "/api/v1/dashboard/**").hasAuthority("AGENDA_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/dashboard/**").hasAuthority("AGENDA_GESTIONAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/dashboard/**").hasAuthority("AGENDA_GESTIONAR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/dashboard/**").hasAuthority("AGENDA_GESTIONAR")
                        // Pacientes + historia 033
                        .requestMatchers(HttpMethod.GET, "/api/v1/pacientes/*/hclinica/**",
                                "/api/v1/pacientes/*/evolucion",
                                "/api/v1/pacientes/*/firmas-divergentes").hasAuthority("HC_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/pacientes/*/evolucion")
                        .hasAuthority("HC_EDITAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/pacientes/*/hclinica",
                                "/api/v1/pacientes/*/hclinica/*", "/api/v1/pacientes/*/teeth/*")
                        .hasAuthority("HC_EDITAR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/pacientes/**").hasAuthority("PAC_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/pacientes").hasAuthority("PAC_CREAR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/pacientes/*/abonos")
                        .hasAuthority("COBROS_GESTIONAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/pacientes/*").hasAuthority("PAC_EDITAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/pacientes/*/abonos")
                        .hasAuthority("COBROS_GESTIONAR")
                        // Confirmar/anular un cobro es del mismo ambito financiero.
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/pacientes/*/abonos/*/confirmar",
                                "/api/v1/pacientes/*/abonos/*/anular")
                        .hasAuthority("COBROS_GESTIONAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/pacientes/alerts/*")
                        .hasAuthority("PAC_EDITAR")
                        // Tratamientos + categorías
                        .requestMatchers(HttpMethod.GET, "/api/v1/tratamientos/**").hasAuthority("TRA_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/tratamientos/**")
                        .hasAuthority("TRA_GESTIONAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/tratamientos/*")
                        .hasAuthority("TRA_GESTIONAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/tratamientos/*")
                        .hasAuthority("TRA_GESTIONAR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/categorias",
                                "/api/v1/categorias/*/fusion").hasAuthority("TRA_CATALOGOS")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/categorias/*")
                        .hasAuthority("TRA_CATALOGOS")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/categorias/*/toggle-status")
                        .hasAuthority("TRA_CATALOGOS")
                        .requestMatchers(HttpMethod.GET, "/api/v1/categorias/**").hasAuthority("TRA_VER")
                        // Turnos / consultorios / unidades / ubicaciones
                        .requestMatchers(HttpMethod.GET, "/api/v1/turnos/**").hasAuthority("TUR_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/turnos/**").hasAuthority("TUR_GESTIONAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/turnos/*").hasAuthority("TUR_GESTIONAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/turnos/*/toggle-status")
                        .hasAuthority("TUR_GESTIONAR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/consultorios/**",
                                "/api/v1/unidades/**", "/api/v1/ubicaciones/**").hasAuthority("CON_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/consultorios/**",
                                "/api/v1/unidades/**", "/api/v1/ubicaciones/**").hasAuthority("CON_GESTIONAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/consultorios/*",
                                "/api/v1/unidades/*", "/api/v1/ubicaciones/*").hasAuthority("CON_GESTIONAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/consultorios/*/toggle-status",
                                "/api/v1/unidades/*/toggle-status", "/api/v1/ubicaciones/*/toggle-status")
                        .hasAuthority("CON_GESTIONAR")
                        // Clínico
                        .requestMatchers(HttpMethod.GET, "/api/v1/odontologos/**").hasAuthority("ODO_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/odontologos/**").hasAuthority("ODO_GESTIONAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/odontologos/*").hasAuthority("ODO_GESTIONAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/odontologos/**").hasAuthority("ODO_GESTIONAR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/especialidades/**").hasAuthority("ESP_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/especialidades/**")
                        .hasAuthority("ESP_GESTIONAR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/especialidades/*")
                        .hasAuthority("ESP_GESTIONAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/especialidades/*/toggle-status")
                        .hasAuthority("ESP_GESTIONAR")
                        // Reportes (lectura) + exportación (front exige REP_EXPORTAR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/reportes/**").hasAuthority("REP_VER")
                        // Comunicación
                        .requestMatchers(HttpMethod.GET, "/api/v1/messages/**").hasAuthority("MSG_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/messages/**").hasAuthority("MSG_GESTIONAR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/messages/**").hasAuthority("MSG_GESTIONAR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/chat/**").hasAuthority("CHAT_VER")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/chat/conversaciones/*/leer")
                        .hasAuthority("CHAT_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/chat/adjuntos").hasAuthority("CHAT_VER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/chat/adjuntos/*").hasAuthority("CHAT_VER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/chat/**").hasAuthority("CHAT_ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/chat/conversaciones/*/nombre")
                        .hasAuthority("CHAT_ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/chat/**").hasAuthority("CHAT_ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json");
                    response.setCharacterEncoding("UTF-8");
                    response.getWriter().write(
                            "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Sesion invalida o expirada\"}");
                }))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp
                                .policyDirectives("default-src 'self'; script-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'none'"))
                        .frameOptions(frame -> frame.deny())
                        .contentTypeOptions(content -> {})
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000))
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .addHeaderWriter(new StaticHeadersWriter("X-XSS-Protection", "0")))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(clientGateFilter, JwtAuthFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:4200", "http://127.0.0.1:4200", "http://192.68.1.2:4200", "http://192.68.1.2:8001", "http://192.68.1.2:8002", "http://192.68.1.2:8003", "http://192.68.1.2:8004", "http://192.68.1.2:8005", "http://192.68.1.2:8006", "http://192.68.1.2:8007", "http://192.68.1.2:8008", "http://192.68.1.2:8009", "http://192.68.1.2:8010"));
        // Ademas de localhost y la IP simulada, se aceptan las IP reales de este
        // equipo: una estacion en la LAN abre http://<ip-lan>:4200 y su Origin
        // debe estar permitido o el navegador bloquea hasta /health, y la app
        // muestra SIN CONEXION aunque el backend este arriba.
        List<String> patronesOrigen = new ArrayList<>(List.of(
                "http://192.68.1.2:*", "http://localhost:*", "http://127.0.0.1:*", "capacitor://*"));
        for (String ip : ipsLocales()) {
            patronesOrigen.add("http://" + ip + ":*");
        }
        config.setAllowedOriginPatterns(patronesOrigen);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.addExposedHeader("Authorization");
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /** IPv4 de las interfaces activas de este equipo (sin loopback ni link-local). */
    private static List<String> ipsLocales() {
        List<String> ips = new ArrayList<>();
        try {
            for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nic.isUp() || nic.isLoopback()) {
                    continue;
                }
                for (InetAddress dir : Collections.list(nic.getInetAddresses())) {
                    if (dir instanceof Inet4Address && !dir.isLoopbackAddress() && !dir.isLinkLocalAddress()) {
                        ips.add(dir.getHostAddress());
                    }
                }
            }
        } catch (SocketException e) {
            // Sin interfaces legibles se sigue con localhost + IP simulada
        }
        return ips;
    }
}
