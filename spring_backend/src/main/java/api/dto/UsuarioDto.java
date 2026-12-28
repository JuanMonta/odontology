package api.dto;

import java.util.List;

public record UsuarioDto(
        String id,
        String code,
        String username,
        String name,
        String role,
        String status,
        String lastAccess,
        String phone,
        String odontologoCodigo,
        String email,
        Boolean debeCambiarClave,
        List<String> perms) {
}