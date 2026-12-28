package api.dto;

import java.math.BigDecimal;

/**
 * Sesion de caja con su arqueo.
 *
 * <p>Los totales y la diferencia se calculan al cerrar; mientras la sesion
 * esta {@code abierta} son null y el front los estima en vivo desde los
 * recibos ligados ({@code GET /caja/{id}/recibos}).
 */
public record CajaSesionDto(
        Long id,
        String consultorioCodigo,
        String consultorioNombre,
        String estado,
        BigDecimal montoInicial,
        String abiertaPor,
        String abiertaAt,
        String observacionesApertura,
        String cerradaPor,
        String cerradaAt,
        BigDecimal totalEfectivo,
        BigDecimal totalOtros,
        BigDecimal totalGeneral,
        int cobrosConfirmados,
        int cobrosPendientes,
        int cobrosAnulados,
        BigDecimal montoSistema,
        BigDecimal montoDeclarado,
        BigDecimal diferencia,
        String observaciones) {
}
