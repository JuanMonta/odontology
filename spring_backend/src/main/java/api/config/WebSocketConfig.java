package api.config;

import api.entities.Usuario;
import api.repositories.UsuarioRepository;
import api.security.CookieAuth;
import api.security.JwtUtil;
import api.services.SesionService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.List;
import java.util.Map;

/**
 * WebSocket STOMP sobre SockJS para el chat en tiempo real.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>{@code GET /ws} — handshake (SockJS). El JWT viaja como query param
 *       {@code ?token=...} porque los navegadores no permiten headers en el
 *       primer salto SockJS.</li>
 *   <li>{@code /app/chat.enviar} — persistir y difundir una transmisión.</li>
 *   <li>{@code /app/chat.escribiendo} — indicador de escritura efímero.</li>
 *   <li>{@code /topic/chat/{id}} — transmisiones nuevas de una conversación.</li>
 *   <li>{@code /topic/chat/{id}/typing} — indicador de escritura.</li>
 *   <li>{@code /topic/presencia} — lista de tripulación conectada.</li>
 * </ul>
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtUtil jwtUtil;
    private final UsuarioRepository usuarioRepository;
    private final SesionService sesionService;

    /**
     * Origenes aceptados en el handshake de SockJS.
     *
     * <p>En desarrollo la pagina se sirve en {@code http://localhost:4200}, pero
     * la estacion empaquetada sirve la aplicacion desde
     * {@code http://127.0.0.1:<puerto libre>} (matriz 4200-4900). Por eso no se
     * puede fijar un puerto unico: se aceptan patrones de cualquier puerto local.
     *
     * <p>Esto no abre un hueco: {@code ClientGateFilter} sigue exigiendo la marca
     * de escritorio en {@code /ws/**} y el handshake exige un JWT vigente.
     */
    private static final List<String> ORIGENES_PERMITIDOS = List.of(
            "http://localhost:*",
            "http://127.0.0.1:*",
            "http://[::1]:*");

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(ORIGENES_PERMITIDOS.toArray(new String[0]))
                .addInterceptors(handshakeInterceptor())
                .withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);
                if (accessor.getSessionAttributes() != null
                        && accessor.getSessionAttributes().containsKey("usuario")) {
                    // El principal del socket es el Authentication de Spring
                    // Security (nombre = toString de la entidad), inutilizable para
                    // resolver el remitente. Se normaliza siempre con el usuario
                    // validado por JWT en el handshake (attributes.put("usuario")).
                    Usuario usuario = (Usuario) accessor.getSessionAttributes().get("usuario");
                    accessor.setUser(new UsuarioPrincipal(usuario));
                    return MessageBuilder.createMessage(message.getPayload(), accessor.getMessageHeaders());
                }
                return message;
            }
        });
    }

    private HandshakeInterceptor handshakeInterceptor() {
        return new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                           WebSocketHandler wsHandler, Map<String, Object> attributes) {
                String token = tokenFrom(request);
                                if (token == null || token.isBlank()) {
                                    return false;
                                }
                try {
                    Map<String, Object> claims = jwtUtil.parse(token);
                    String codigo = (String) claims.get("sub");
                    String jti = (String) claims.get("jti");
                    Usuario usuario = usuarioRepository.findById(codigo).orElse(null);
                    boolean sesionVigente = jti != null && !jti.isBlank()
                            && sesionService.esValida(codigo, jti);
                    if (usuario == null || !"activo".equals(usuario.getEstado()) || !sesionVigente) {
                        return false;
                    }
                    attributes.put("usuario", usuario);
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }

            private String tokenFrom(ServerHttpRequest request) {
                    if (request instanceof ServletServerHttpRequest servlet) {
                        return CookieAuth.token(servlet.getServletRequest());
                    }
                    return null;
                }

                @Override
                public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                       WebSocketHandler wsHandler, Exception exception) {
            }
        };
    }

    /** Principal STOMP con el Usuario completo para resolver remitente en @MessageMapping. */
    public record UsuarioPrincipal(Usuario usuario)
            implements java.security.Principal {
        @Override
        public String getName() {
            return usuario.getCodigo();
        }
    }

    /** Patrones de origen que acepta el handshake (ver {@link #ORIGENES_PERMITIDOS}). */
    public List<String> allowedOrigins() {
        return ORIGENES_PERMITIDOS;
    }
}
