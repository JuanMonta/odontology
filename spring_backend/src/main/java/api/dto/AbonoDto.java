package api.dto;

import java.math.BigDecimal;

/**
 * Registro de un cobro (abono) sobre la cuenta del paciente.
 *
 * @param monto          importe cobrado; debe ser mayor que cero
 * @param metodo         codigo del catalogo {@code metodos_pago} (obligatorio)
 * @param referencia     numero de comprobante / ID de transaccion; obligatorio
 *                       si el metodo tiene {@code requiereReferencia}
 * @param facturaNumero  numero del comprobante fiscal del SRI (opcional)
 */
public record AbonoDto(
        BigDecimal monto,
        String metodo,
        String referencia,
        String facturaNumero) {
}
