package api.dto;

import java.math.BigDecimal;

/**
 * Apertura de caja de un punto de cobro.
 *
 * @param consultorioCodigo  punto fisico (catalogo {@code consultorios})
 * @param montoInicial       fondo fijo para sencillo; null equivale a 0
 * @param observaciones      nota opcional de la apertura
 */
public record CajaAperturaDto(
        String consultorioCodigo,
        BigDecimal montoInicial,
        String observaciones) {
}
