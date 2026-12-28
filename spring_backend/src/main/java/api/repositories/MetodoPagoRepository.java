package api.repositories;

import api.entities.MetodoPago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import java.util.List;
import java.util.Optional;

/**
 * Catalogo de metodos de pago. Los metodos no se borran: se desactivan
 * ({@code activo = false}) para no dejar movimientos historicos huerfanos.
 */
@RepositoryRestResource(exported = false)
public interface MetodoPagoRepository extends JpaRepository<MetodoPago, String> {

    List<MetodoPago> findByActivoTrueOrderByOrdenAscNombreAsc();

    List<MetodoPago> findAllByOrderByOrdenAscNombreAsc();

    Optional<MetodoPago> findByNombre(String nombre);
}
