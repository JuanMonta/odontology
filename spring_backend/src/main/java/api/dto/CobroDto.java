package api.dto;

import java.math.BigDecimal;

/**
 * Recibo de pago interno (no es la factura del SRI). Une el movimiento de
 * cuenta con el nombre del paciente para poder listar los cobros sin pedir
 * el detalle de cada expediente.
 */
public record CobroDto(
        Long id,
        String pacienteId,
        String pacienteNombre,
        String fecha,
        String concepto,
        BigDecimal monto,
        String metodoCodigo,
        String metodoNombre,
        String referencia,
        String facturaNumero,
        String estado,
        String registradoPor,
        String confirmadoPor,
        String anuladoMotivo,
        Long cajaSesionId) {
}
