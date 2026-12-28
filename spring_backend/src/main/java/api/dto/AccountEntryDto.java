package api.dto;

import java.math.BigDecimal;

/**
 * Movimiento de cuenta del paciente.
 *
 * <p>{@code method} conserva el contrato historico (codigo del metodo) para no
 * romper el frontend. Los campos nuevos:
 * <ul>
 *   <li>{@code metodoNombre}: nombre congelado al momento del cobro.</li>
 *   <li>{@code estado}: confirmado / pendiente / anulado.</li>
 *   <li>{@code referencia}, {@code facturaNumero}: soportes del cobro.</li>
 *   <li>{@code registradoPor}, {@code confirmadoPor}: atribucion por usuario
 *       aunque dos recepcionistas compartan el mismo punto de caja.</li>
 *   <li>{@code cajaSesionId}: sesion de caja a la que entra el cobro (arqueo).</li>
 * </ul>
 */
public record AccountEntryDto(
        Long id,
        String date,
        String concept,
        BigDecimal amount,
        String type,
        String method,
        String metodoNombre,
        String referencia,
        String facturaNumero,
        String estado,
        String registradoPor,
        String confirmadoPor,
        String anuladoMotivo,
        String anuladoPor,
        String appointmentId,
        String tratamientoCodigo,
        String odontologoCodigo,
        String consultorioCodigo,
        Long cajaSesionId) {
}
