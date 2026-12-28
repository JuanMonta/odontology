package api.dto;

import java.math.BigDecimal;

/**
 * Total cobrado por metodo de pago en un rango. Los metodos son dinamicos
 * (catalogo {@code metodos_pago}), asi que el reporte no puede tener una
 * columna fija por metodo.
 */
public record ReporteTotalMetodoDto(
        String metodoCodigo,
        String metodoNombre,
        BigDecimal total) {
}
