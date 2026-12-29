package api.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Emisor/validador de JWT HS256 con Nimbus JOSE+JWT.
 *
 * <p>El parser mínimo propio se reemplaza por la librería estándar: valida la
 * firma con {@code MACVerifier}, rechaza cualquier algoritmo distinto de
 * {@code HS256} (incluido {@code none}) y exige emisor y audiencia. Claims:
 * {@code sub}, {@code name}, {@code rol}, {@code perms} (permisos RBAC
 * separados por espacio), {@code jti}, {@code iat}/{@code exp} y los nuevos
 * {@code iss}/{@code aud}.</p>
 */
public final class JwtUtil {

    private static final JWSAlgorithm ALGORITHM = JWSAlgorithm.HS256;

    private final byte[] secret;
    private final String issuer;
    private final String audience;
    private final MACSigner signer;
    private final MACVerifier verifier;

    public JwtUtil(String secret) {
        this(secret, "SAS_ODONTOLOGIA", "saas-clinica-api");
    }

    public JwtUtil(String secret, String issuer, String audience) {
        if (secret == null || secret.length() < 16) {
            throw new IllegalArgumentException("JWT secret debe tener al menos 16 caracteres");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("JWT issuer es obligatorio");
        }
        if (audience == null || audience.isBlank()) {
            throw new IllegalArgumentException("JWT audience es obligatoria");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.issuer = issuer;
        this.audience = audience;
        var key = new javax.crypto.spec.SecretKeySpec(this.secret, "HmacSHA256");
                try {
                    this.signer = new MACSigner(key);
                    this.verifier = new MACVerifier(key);
                } catch (Exception e) {
                    throw new IllegalArgumentException("Clave JWT inválida", e);
                }
    }

    public String create(String subject, String name, String rol, long ttlMillis) {
        return create(subject, name, rol, "", ttlMillis, UUID.randomUUID().toString());
    }

    public String create(String subject, String name, String rol, String perms, long ttlMillis) {
        return create(subject, name, rol, perms, ttlMillis, UUID.randomUUID().toString());
    }

    public String create(String subject, String name, String rol, String perms, long ttlMillis, String jti) {
        Instant now = Instant.now();
        String jtiFinal = (jti == null || jti.isBlank()) ? UUID.randomUUID().toString() : jti;
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(subject)
                .claim("name", name)
                .claim("rol", rol)
                .claim("perms", perms == null ? "" : perms)
                                .claim("jti", jtiFinal)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusMillis(ttlMillis)))
                .issuer(issuer)
                .audience(List.of(audience))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(ALGORITHM), claims);
        try {
            jwt.sign(signer);
        } catch (JOSEException e) {
            throw new IllegalStateException("No se pudo firmar JWT", e);
        }
        return jwt.serialize();
    }

    /**
     * Valida firma, algoritmo, emisor, audiencia y expiración.
     *
     * @return claims normalizados; lanza {@link IllegalArgumentException} si el
     *         token no es un HS256 emitido por este emisor para esta audiencia.
     */
    public Map<String, Object> parse(String token) {
        SignedJWT jwt;
        try {
            jwt = SignedJWT.parse(token);
        } catch (Exception e) {
            throw new IllegalArgumentException("JWT malformado", e);
        }
        if (jwt.getHeader().getAlgorithm() != ALGORITHM) {
            // Niega alg:none y cualquier otro algoritmo (RS/ES/PS...) antes de
            // intentar verificar con la clave HMAC.
            throw new IllegalArgumentException("Algoritmo JWT no permitido");
        }
        boolean firmado;
        try {
            firmado = jwt.verify(verifier);
        } catch (JOSEException e) {
            throw new IllegalArgumentException("Firma JWT inválida", e);
        }
        if (!firmado) {
            throw new IllegalArgumentException("Firma JWT inválida");
        }
        JWTClaimsSet claims;
        try {
            claims = jwt.getJWTClaimsSet();
        } catch (Exception e) {
            throw new IllegalArgumentException("Claims JWT inválidos", e);
        }
        if (!Objects.equals(issuer, claims.getIssuer())
                || claims.getAudience() == null
                || !claims.getAudience().contains(audience)) {
            throw new IllegalArgumentException("Emisor o audiencia JWT no permitidos");
        }
        Date expira = claims.getExpirationTime();
        if (expira == null || !expira.toInstant().isAfter(Instant.now())) {
            throw new IllegalArgumentException("JWT expirado");
        }

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("sub", claims.getSubject());
        map.put("name", claims.getClaim("name"));
        map.put("rol", claims.getClaim("rol"));
        map.put("perms", claims.getClaim("perms"));
        map.put("jti", claims.getClaim("jti"));
        Date emitido = claims.getIssueTime();
        map.put("iat", emitido == null ? null : emitido.toInstant().getEpochSecond());
        map.put("exp", expira.toInstant().getEpochSecond());
        map.put("iss", claims.getIssuer());
        map.put("aud", claims.getAudience());
        return map;
    }
}