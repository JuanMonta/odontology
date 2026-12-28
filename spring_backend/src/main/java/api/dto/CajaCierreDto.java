package api.dto;

import java.math.BigDecimal;

/**
 * Cierre de caja con arqueo.
 *
 * @param montoDeclarado  efectivo fisicamente contado; obligatorio
 * @param observaciones   obligatoria cuando el arqueo tiene diferencia
 */
public record CajaCierreDto(
        BigDecimal montoDeclarado,
        String observaciones) {
}
