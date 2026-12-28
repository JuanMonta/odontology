package api.dto;

/**
 * Punto fisico de cobro disponible para abrir caja.
 *
 * <p>El punto es un consultorio no inactivo; {@code cajaAbierta} indica si ese
 * punto ya tiene una sesion en curso (no se puede abrir una segunda).
 */
public record CajaPuntoDto(
        String codigo,
        String nombre,
        String unidad,
        String ubicacion,
        String estado,
        boolean cajaAbierta) {
}
