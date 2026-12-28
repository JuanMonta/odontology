package api.services;

import api.dto.MetodoPagoDraftDto;
import api.dto.MetodoPagoDto;
import api.entities.MetodoPago;
import api.repositories.MetodoPagoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/**
 * Catalogo de metodos de pago (tabla {@code metodos_pago}).
 *
 * <p>Reglas:
 * <ul>
 *   <li>El nombre no se repite (comparacion sin distinguir mayusculas).</li>
 *   <li>Los metodos NO se borran: {@code toggle-status} los desactiva para que
 *       los cobros historicos sigan apuntando a una fila valida.</li>
 *   <li>El orden define como se presentan en el formulario de cobro.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class MetodosPagoService {

    private static final String PREFIJO = "MPA";
    private static final String FORMATO = "MPA-%03d";

    private final MetodoPagoRepository metodoPagoRepository;
    private final CodigoService codigoService;
    private final CatalogSnapshotService snapshots;

    @Transactional(readOnly = true)
    public List<MetodoPagoDto> list() {
        return metodoPagoRepository.findAllByOrderByOrdenAscNombreAsc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MetodoPagoDto> listActivos() {
        return metodoPagoRepository.findByActivoTrueOrderByOrdenAscNombreAsc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public MetodoPagoDto add(MetodoPagoDraftDto draft) {
        String nombre = normalizarNombre(draft.nombre());
        validarNombreUnico(nombre, null);

        MetodoPago metodo = MetodoPago.builder()
                .codigo(codigoService.nextCodigo(PREFIJO, FORMATO))
                .nombre(nombre)
                .requiereReferencia(Boolean.TRUE.equals(draft.requiereReferencia()))
                .requiereConfirmacion(Boolean.TRUE.equals(draft.requiereConfirmacion()))
                .orden(draft.orden() == null ? siguienteOrden() : draft.orden())
                .activo(true)
                .build();

        MetodoPago guardado = metodoPagoRepository.save(metodo);
        snapshots.registrar(CatalogSnapshotService.ENTIDAD_METODO_PAGO, guardado.getCodigo(),
                CatalogSnapshotService.ACCION_CREAR, null, guardado.getNombre(), null);
        return toDto(guardado);
    }

    @Transactional
    public MetodoPagoDto update(String code, MetodoPagoDraftDto draft) {
        MetodoPago metodo = metodoPagoRepository.findById(code)
                .orElseThrow(() -> new IllegalArgumentException("METODO DE PAGO NO ENCONTRADO: " + code));

        String nombreAnterior = metodo.getNombre();
        String nombre = normalizarNombre(draft.nombre());
        validarNombreUnico(nombre, code);

        metodo.setNombre(nombre);
        if (draft.requiereReferencia() != null) {
            metodo.setRequiereReferencia(draft.requiereReferencia());
        }
        if (draft.requiereConfirmacion() != null) {
            metodo.setRequiereConfirmacion(draft.requiereConfirmacion());
        }
        if (draft.orden() != null) {
            metodo.setOrden(draft.orden());
        }

        MetodoPago guardado = metodoPagoRepository.save(metodo);
        snapshots.registrar(CatalogSnapshotService.ENTIDAD_METODO_PAGO, guardado.getCodigo(),
                CatalogSnapshotService.ACCION_EDITAR, nombreAnterior, guardado.getNombre(), null);
        return toDto(guardado);
    }

    @Transactional
    public MetodoPagoDto toggleStatus(String code) {
        MetodoPago metodo = metodoPagoRepository.findById(code)
                .orElseThrow(() -> new IllegalArgumentException("METODO DE PAGO NO ENCONTRADO: " + code));
        metodo.setActivo(!Boolean.TRUE.equals(metodo.getActivo()));
        MetodoPago guardado = metodoPagoRepository.save(metodo);
        snapshots.registrar(CatalogSnapshotService.ENTIDAD_METODO_PAGO, guardado.getCodigo(),
                Boolean.TRUE.equals(guardado.getActivo())
                        ? CatalogSnapshotService.ACCION_ACTIVAR
                        : CatalogSnapshotService.ACCION_DESACTIVAR,
                null, guardado.getNombre(), null);
        return toDto(guardado);
    }

    private void validarNombreUnico(String nombre, String codigoActual) {
        boolean duplicado = metodoPagoRepository.findAll().stream()
                .anyMatch(m -> m.getNombre().equalsIgnoreCase(nombre)
                        && (codigoActual == null || !m.getCodigo().equals(codigoActual)));
        if (duplicado) {
            throw new IllegalArgumentException("EL METODO DE PAGO YA EXISTE: " + nombre.toUpperCase());
        }
    }

    private int siguienteOrden() {
        return metodoPagoRepository.findAll().stream()
                .map(MetodoPago::getOrden)
                .filter(java.util.Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(0) + 1;
    }

    private static String normalizarNombre(String valor) {
        String limpio = valor == null ? "" : valor.trim();
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("EL NOMBRE DEL METODO DE PAGO ES OBLIGATORIO");
        }
        if (limpio.length() > 60) {
            throw new IllegalArgumentException("EL NOMBRE NO PUEDE SUPERAR 60 CARACTERES");
        }
        return limpio;
    }

    private MetodoPagoDto toDto(MetodoPago m) {
        return new MetodoPagoDto(
                m.getCodigo(),
                m.getCodigo(),
                m.getNombre(),
                Boolean.TRUE.equals(m.getRequiereReferencia()),
                Boolean.TRUE.equals(m.getRequiereConfirmacion()),
                m.getOrden() == null ? 0 : m.getOrden(),
                Boolean.TRUE.equals(m.getActivo()));
    }
}
