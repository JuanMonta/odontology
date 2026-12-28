package api.dto;

/**
 * Alta o edicion de un metodo de pago. El nombre se normaliza (trim + minusculas
 * en la comparacion) y el codigo lo genera {@code CodigoService}.
 */
public record MetodoPagoDraftDto(
        String nombre,
        Boolean requiereReferencia,
        Boolean requiereConfirmacion,
        Integer orden) {
}
