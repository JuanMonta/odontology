package api.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import java.time.Duration;

/**
 * Lectura/escritura de la cookie de sesión {@code SAAS_SESSION}.
 *
 * <p>El JWT viaja en una cookie HttpOnly (inaccesible desde JS) con
 * SameSite=Strict. La bandera Secure se aplica solo si la petición llegó por
 * HTTPS; en la LAN HTTP la cookie queda HttpOnly+SameSite=Strict para no romper
 * el acceso, y se activa Secure en cuanto hay HTTPS/CA privada.
 */
public final class CookieAuth {

    public static final String NAME = "SAAS_SESSION";
    public static final long TTL_SECONDS = 86_400L;

    private CookieAuth() {
    }

    public static String token(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    public static ResponseCookie session(String token, boolean secure) {
        return ResponseCookie.from(NAME, token)
                .httpOnly(true)
                .sameSite("Strict")
                .secure(secure)
                .path("/")
                .maxAge(Duration.ofSeconds(TTL_SECONDS))
                .build();
    }

    public static ResponseCookie clear(boolean secure) {
        return ResponseCookie.from(NAME, "")
                .httpOnly(true)
                .sameSite("Strict")
                .secure(secure)
                .path("/")
                .maxAge(0)
                .build();
    }

    public static void add(HttpServletResponse response, ResponseCookie cookie) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}