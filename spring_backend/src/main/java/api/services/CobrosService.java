package api.services;

import api.dto.CobroDto;
import api.entities.AccountEntry;
import api.entities.Paciente;
import api.repositories.AccountEntryRepository;
import api.repositories.PacienteRepository;
import api.util.FormatoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Listado transversal de recibos de pago (FACTURACION).
 *
 * <p>No crea ni modifica cobros: el alta, la confirmacion y la anulacion viven
 * en {@link PacientesService}. Aqui solo se consultan los movimientos de tipo
 * {@code payment} junto al nombre del paciente.
 */
@Service
@RequiredArgsConstructor
public class CobrosService {

    private final AccountEntryRepository accountRepository;
    private final PacienteRepository pacienteRepository;

    @Transactional(readOnly = true)
    public List<CobroDto> list(LocalDate desde, LocalDate hasta, String estado, String q) {
        return mapear(cargar(desde, hasta).stream()
                .filter(e -> coincideEstado(e, estado))
                .toList(), q);
    }

    /** Recibos ligados a una sesion de caja (verificacion del arqueo). */
    @Transactional(readOnly = true)
    public List<CobroDto> porSesion(Long cajaSesionId) {
        return mapear(accountRepository.findByCajaSesionIdOrderByFechaDescIdDesc(cajaSesionId), null);
    }

    private List<CobroDto> mapear(List<AccountEntry> cobros, String q) {
        Map<String, Paciente> pacientes = pacienteRepository
                .findAllById(cobros.stream().map(AccountEntry::getPacienteId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(Paciente::getId, Function.identity()));

        String termino = normalizar(q);
        return cobros.stream()
                .map(e -> toDto(e, pacientes.get(e.getPacienteId())))
                .filter(c -> coincideTexto(c, termino))
                .toList();
    }

    private List<AccountEntry> cargar(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null) {
            return accountRepository.findByTipoAndFechaBetweenOrderByFechaDescIdDesc(
                    AccountEntry.Tipo.payment, desde, hasta);
        }
        return accountRepository.findByTipoOrderByFechaDescIdDesc(AccountEntry.Tipo.payment);
    }

    private static boolean coincideEstado(AccountEntry e, String estado) {
        String filtro = normalizar(estado);
        if (filtro == null || "todos".equals(filtro)) {
            return true;
        }
        return e.getEstado() != null && e.getEstado().name().equals(filtro);
    }

    private static boolean coincideTexto(CobroDto c, String termino) {
        if (termino == null) {
            return true;
        }
        return contiene(c.pacienteNombre(), termino)
                || contiene(c.referencia(), termino)
                || contiene(c.facturaNumero(), termino)
                || contiene(c.metodoNombre(), termino)
                || contiene(c.registradoPor(), termino);
    }

    private static boolean contiene(String valor, String termino) {
        return valor != null && valor.toLowerCase().contains(termino);
    }

    private static CobroDto toDto(AccountEntry e, Paciente p) {
        String nombre = p == null
                ? null
                : (p.getNombres() + " " + p.getApellidos()).trim();
        return new CobroDto(
                e.getId(),
                e.getPacienteId(),
                nombre,
                FormatoUtil.fecha(e.getFecha()),
                e.getConcepto(),
                e.getMonto(),
                e.getMetodoCodigo() != null
                        ? e.getMetodoCodigo()
                        : (e.getMetodo() == null ? null : e.getMetodo().name()),
                e.getMetodoNombre(),
                e.getReferencia(),
                e.getFacturaNumero(),
                e.getEstado() == null ? null : e.getEstado().name(),
                e.getRegistradoPor(),
                e.getConfirmadoPor(),
                e.getAnuladoMotivo(),
                e.getCajaSesionId());
    }

    private static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim().toLowerCase();
        return limpio.isEmpty() ? null : limpio;
    }
}
