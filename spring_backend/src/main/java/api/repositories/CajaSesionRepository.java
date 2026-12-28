package api.repositories;

import api.entities.CajaSesion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@RepositoryRestResource(exported = false)
public interface CajaSesionRepository extends JpaRepository<CajaSesion, Long> {

    Optional<CajaSesion> findByAbiertaPorAndEstado(String abiertaPor, CajaSesion.Estado estado);

    boolean existsByAbiertaPorAndEstado(String abiertaPor, CajaSesion.Estado estado);

    boolean existsByConsultorioCodigoAndEstado(String consultorioCodigo, CajaSesion.Estado estado);

    List<CajaSesion> findByEstadoOrderByAbiertaAtDescIdDesc(CajaSesion.Estado estado);

    List<CajaSesion> findAllByOrderByAbiertaAtDescIdDesc();

    List<CajaSesion> findByAbiertaAtBetweenOrderByAbiertaAtDescIdDesc(
            LocalDateTime desde, LocalDateTime hasta);

    List<CajaSesion> findByEstadoAndAbiertaAtBetweenOrderByAbiertaAtDescIdDesc(
            CajaSesion.Estado estado, LocalDateTime desde, LocalDateTime hasta);
}
