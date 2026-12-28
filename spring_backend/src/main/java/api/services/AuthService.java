package api.services;

import api.dto.AuthLoginDto;
import api.dto.AuthResponseDto;
import api.entities.Usuario;
import api.repositories.UsuarioRepository;
import api.security.CookieAuth;
import api.security.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * Autenticación por usuario y contraseña (tabla {@code usuarios}). Emite un JWT
 * HS256 firmado con el secreto de {@code application.yaml}; el token viaja en
 * la cookie HttpOnly {@code SAAS_SESSION} y, para clientes no navegador que no
 * envían la marca web, también puede devolverse en el body del login. Cada login
 * abre una sesión única por usuario (tabla {@code usuario_sesion}) que reemplaza
 * la anterior.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final UsuariosService usuariosService;
    private final JwtUtil jwtUtil;
    private final LoginThrottleService loginThrottle;
    private final SesionService sesionService;

    public AuthResponseDto login(AuthLoginDto login, HttpServletRequest request,
                                HttpServletResponse response) {
        String username = login.username() == null ? "" : login.username().trim();
        if (loginThrottle.estaBloqueado(username)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "DEMASIADOS INTENTOS FALLIDOS — REINTENTA EN "
                    + loginThrottle.segundosDeBloqueo(username) + " SEGUNDOS");
        }
        Usuario usuario = usuarioRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("USUARIO O CONTRASEÑA INCORRECTOS"));
        if (!"activo".equals(usuario.getEstado())) {
            throw new IllegalArgumentException("CUENTA SUSPENDIDA");
        }
        String hash = usuario.getPasswordHash();
        if (hash == null || hash.isEmpty() || !BCrypt.checkpw(login.password(), hash)) {
            loginThrottle.registrarFallo(username);
            throw new IllegalArgumentException("USUARIO O CONTRASEÑA INCORRECTOS");
        }
        loginThrottle.limpiar(username);
        // Reset por administrador: el ingreso válido solo habilita el cambio de
        // clave (403); el front bloquea la navegación hasta re-establecerla.
        if (Boolean.TRUE.equals(usuario.getDebeCambiarClave())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "DEBE_CAMBIAR_CLAVE");
        }
        // Permisos efectivos RBAC: SUPER_ADMIN implica el catálogo completo.
        List<String> perms = usuariosService.permisosDeRol(usuario.getRol());
        if (perms.contains("SUPER_ADMIN")) {
            perms = usuariosService.listPermisos().stream().map(api.dto.PermisoDto::codigo).toList();
        }
        // Sesión única por usuario: reemplaza la anterior. El token viejo (otra
        // estación) queda invalidado y su front recibe 401 SESION_REEMPLAZADA.
        String jti = UUID.randomUUID().toString();
        String token = jwtUtil.create(
                usuario.getCodigo(), usuario.getNombre(), usuario.getRol(),
                String.join(" ", perms), 86_400_000L, jti);
        sesionService.reemplazar(usuario.getCodigo(), jti,
                request == null ? null : request.getRemoteAddr(),
                request == null ? null : truncar(request.getHeader("User-Agent"), 255));
        // La cookie es la que usa el navegador para las llamadas y el handshake
        // WS; el SPA no debe leerla ni almacenar el token en localStorage.
        CookieAuth.add(response, CookieAuth.session(token, request.isSecure()));
        return new AuthResponseDto(
                token, usuario.getCodigo(), usuario.getUsername(), usuario.getNombre(),
                usuario.getRol(), perms);
    }

    /** Logout: cierra la sesión activa si el jti aún es el vigente y borra la cookie. */
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        String token = CookieAuth.token(request);
        if (token != null && !token.isBlank()) {
            try {
                java.util.Map<String, Object> claims = jwtUtil.parse(token);
                String codigo = (String) claims.get("sub");
                String jti = (String) claims.get("jti");
                if (codigo != null && jti != null && !jti.isBlank()) {
                    sesionService.cerrar(codigo, jti);
                }
            } catch (Exception ignored) {
                // Token inválido o vencido: el logout es best-effort (204 igualmente).
            }
        }
        CookieAuth.add(response, CookieAuth.clear(request.isSecure()));
    }

    private static String truncar(String valor, int max) {
        if (valor == null) {
            return null;
        }
        return valor.length() <= max ? valor : valor.substring(0, max);
    }
}