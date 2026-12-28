package api.dto;

import java.util.List;

public record AuthResponseDto(
        String token,
        String code,
        String username,
        String name,
        String role,
        List<String> perms) {
}