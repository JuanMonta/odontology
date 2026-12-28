package api.dto;

/**
 * Metodo de pago del catalogo (tabla {@code metodos_pago}).
 *
 * <p>{@code requiereReferencia} indica que el cobro debe traer numero de
 * comprobante o ID de transaccion. {@code requiereConfirmacion} indica que el
 * cobro nace pendiente hasta que recepcion lo verifique contra el banco.
 *
 * <p>{@code activo = false} oculta el metodo del formulario de cobro, pero no
 * borra los movimientos historicos que lo usaron.
 */
public record MetodoPagoDto(
        String code,
        String id,
        String nombre,
        boolean requiereReferencia,
        boolean requiereConfirmacion,
        int orden,
        boolean activo) {
}
