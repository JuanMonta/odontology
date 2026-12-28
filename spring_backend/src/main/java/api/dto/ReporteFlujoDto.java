package api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Flujo de caja del rango: serie por dia + totales.
 *
 * <p>{@code pagosEfectivo} y {@code pagosTarjeta} se conservan por
 * compatibilidad con la pantalla actual. {@code pagosPorMetodo} es la fuente
 * real cuando la clinica agrega metodos nuevos en Configuracion.
 */
public record ReporteFlujoDto(
        List<ReporteFlujoItemDto> porDia,
        BigDecimal totalCargos,
        BigDecimal totalPagos,
        BigDecimal totalNeto,
        BigDecimal pagosEfectivo,
        BigDecimal pagosTarjeta,
        List<ReporteTotalMetodoDto> pagosPorMetodo,
        LocalDate desde,
        LocalDate hasta) {
}
