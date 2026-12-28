package api.services;

import api.dto.CajaAperturaDto;
import api.dto.CajaCierreDto;
import api.dto.CajaPuntoDto;
import api.dto.CajaSesionDto;
import api.dto.CobroDto;
import api.entities.AccountEntry;
import api.entities.CajaSesion;
import api.entities.Consultorio;
import api.entities.Usuario;
import api.repositories.AccountEntryRepository;
import api.repositories.CajaSesionRepository;
import api.repositories.ConsultorioRepository;
import api.util.FormatoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Caja: apertura y cierre de sesiones por punto fisico (consultorio) con
 * arqueo al cerrar.
 *
 * <p>Reglas:
 * <ul>
 *   <li>Solo una sesion abierta por punto (clave {@code uq_caja_abierta}) y
 *       una por usuario: dos recepcionistas pueden operar estaciones
 *       simultaneas en puntos distintos.</li>
 *   <li>Cada cobro se liga a la sesion abierta de quien lo registro
 *       ({@code account_entries.caja_sesion_id}); sin sesion abierta queda
 *       sin ligar y no descuadra nada.</li>
 *   <li>Arqueo al cerrar: fondo inicial + cobros confirmados en efectivo
 *       (metodo {@code EFECTIVO}) contra el efectivo declarado. Con
 *       diferencia, las observaciones son obligatorias.</li>
 *   <li>Las sesiones no se borran: el historial de arqueo es auditoria.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class CajaService {

    /** Metodo de fabrica: el unico cuyo dinero entra fisicamente en la caja. */
    private static final String METODO_EFECTIVO = "EFECTIVO";

    private final CajaSesionRepository sesionRepository;
    private final ConsultorioRepository consultorioRepository;
    private final AccountEntryRepository accountRepository;
    private final CobrosService cobrosService;

    /** Puntos de cobro disponibles (consultorios no inactivos) y su estado de caja. */
    @Transactional(readOnly = true)
    public List<CajaPuntoDto> puntos() {
        Set<String> abiertos = new HashSet<>();
        sesionRepository.findByEstadoOrderByAbiertaAtDescIdDesc(CajaSesion.Estado.abierta)
                .forEach(s -> abiertos.add(s.getConsultorioCodigo()));

        return consultorioRepository.findAll().stream()
                .filter(c -> c.getEstado() != Consultorio.Estado.inactivo)
                .sorted(Comparator.comparing(Consultorio::getCodigo))
                .map(c -> new CajaPuntoDto(
                        c.getCodigo(),
                        c.getNombre(),
                        c.getUnidad(),
                        c.getUbicacion(),
                        c.getEstado().name(),
                        abiertos.contains(c.getCodigo())))
                .toList();
    }

    /** Sesion abierta del usuario actual, o null si no tiene caja abierta. */
    @Transactional(readOnly = true)
    public CajaSesionDto activa() {
        return sesionRepository
                .findByAbiertaPorAndEstado(usuarioActual().getCodigo(), CajaSesion.Estado.abierta)
                .map(this::toDto)
                .orElse(null);
    }

    /** Historial de sesiones filtrado por rango de apertura y estado. */
    @Transactional(readOnly = true)
    public List<CajaSesionDto> list(LocalDate desde, LocalDate hasta, String estado) {
        CajaSesion.Estado filtro = parseEstado(estado);
        LocalDateTime desdeAt = desde == null ? null : desde.atStartOfDay();
        LocalDateTime hastaAt = hasta == null ? null : hasta.atTime(LocalTime.MAX);

        List<CajaSesion> filas;
        if (desdeAt != null && hastaAt != null) {
            filas = filtro == null
                    ? sesionRepository.findByAbiertaAtBetweenOrderByAbiertaAtDescIdDesc(desdeAt, hastaAt)
                    : sesionRepository.findByEstadoAndAbiertaAtBetweenOrderByAbiertaAtDescIdDesc(filtro, desdeAt, hastaAt);
        } else {
            filas = filtro == null
                    ? sesionRepository.findAllByOrderByAbiertaAtDescIdDesc()
                    : sesionRepository.findByEstadoOrderByAbiertaAtDescIdDesc(filtro);
        }
        return filas.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public CajaSesionDto detail(Long id) {
        CajaSesion sesion = sesionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("SESION DE CAJA NO ENCONTRADA: " + id));
        return toDto(sesion);
    }

    /** Recibos ligados a la sesion (verificacion del arqueo). */
    @Transactional(readOnly = true)
    public List<CobroDto> recibos(Long id) {
        if (!sesionRepository.existsById(id)) {
            throw new IllegalArgumentException("SESION DE CAJA NO ENCONTRADA: " + id);
        }
        return cobrosService.porSesion(id);
    }

    /**
     * Abre la caja de un punto con fondo inicial.
     * Requiere permiso {@code CAJA_ABRIR} (regla en SecurityConfig).
     */
    @Transactional
    public CajaSesionDto abrir(CajaAperturaDto draft) {
        Usuario usuario = usuarioActual();
        String codigo = normalizar(draft == null ? null : draft.consultorioCodigo());
        if (codigo == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "EL PUNTO DE COBRO ES OBLIGATORIO");
        }
        Consultorio punto = consultorioRepository.findById(codigo)
                .filter(c -> c.getEstado() != Consultorio.Estado.inactivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "PUNTO DE COBRO NO VALIDO O INACTIVO: " + codigo));

        if (sesionRepository.existsByAbiertaPorAndEstado(usuario.getCodigo(), CajaSesion.Estado.abierta)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "YA TIENES UNA SESION DE CAJA ABIERTA");
        }
        if (sesionRepository.existsByConsultorioCodigoAndEstado(codigo, CajaSesion.Estado.abierta)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "EL PUNTO " + punto.getNombre() + " YA TIENE UNA CAJA ABIERTA");
        }

        BigDecimal fondo = draft.montoInicial() == null ? BigDecimal.ZERO : draft.montoInicial();
        if (fondo.signum() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "EL FONDO INICIAL NO PUEDE SER NEGATIVO");
        }

        CajaSesion sesion = CajaSesion.builder()
                .consultorioCodigo(codigo)
                .estado(CajaSesion.Estado.abierta)
                .montoInicial(fondo)
                .abiertaPor(usuario.getCodigo())
                .abiertaAt(LocalDateTime.now())
                .observacionesApertura(normalizar(draft.observaciones()))
                .build();
        return toDto(sesionRepository.save(sesion));
    }

    /**
     * Cierra la sesion y registra el arqueo: efectivo confirmado + fondo
     * inicial contra el efectivo declarado. Requiere {@code CAJA_CERRAR}.
     */
    @Transactional
    public CajaSesionDto cerrar(Long id, CajaCierreDto draft) {
        Usuario usuario = usuarioActual();
        CajaSesion sesion = sesionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("SESION DE CAJA NO ENCONTRADA: " + id));
        if (sesion.getEstado() != CajaSesion.Estado.abierta) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "LA SESION DE CAJA YA ESTA CERRADA");
        }
        if (draft == null || draft.montoDeclarado() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "EL EFECTIVO CONTADO ES OBLIGATORIO");
        }
        BigDecimal declarado = draft.montoDeclarado();
        if (declarado.signum() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "EL EFECTIVO CONTADO NO PUEDE SER NEGATIVO");
        }

        BigDecimal efectivo = BigDecimal.ZERO;
        BigDecimal otros = BigDecimal.ZERO;
        int confirmados = 0;
        int pendientes = 0;
        int anulados = 0;
        for (AccountEntry cobro : accountRepository.findByCajaSesionIdOrderByFechaDescIdDesc(id)) {
            if (cobro.getTipo() != AccountEntry.Tipo.payment) {
                continue;
            }
            AccountEntry.Estado estado =
                    cobro.getEstado() == null ? AccountEntry.Estado.confirmado : cobro.getEstado();
            switch (estado) {
                case confirmado -> {
                    confirmados++;
                    if (esEfectivo(cobro)) {
                        efectivo = efectivo.add(cobro.getMonto());
                    } else {
                        otros = otros.add(cobro.getMonto());
                    }
                }
                case pendiente -> pendientes++;
                case anulado -> anulados++;
            }
        }

        BigDecimal sistema = sesion.getMontoInicial().add(efectivo);
        BigDecimal diferencia = declarado.subtract(sistema);
        String observaciones = normalizar(draft.observaciones());
        if (diferencia.signum() != 0 && observaciones == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "LA DIFERENCIA DE ARQUEO REQUIERE OBSERVACIONES");
        }

        sesion.setEstado(CajaSesion.Estado.cerrada);
        sesion.setCerradaPor(usuario.getCodigo());
        sesion.setCerradaAt(LocalDateTime.now());
        sesion.setTotalEfectivo(efectivo);
        sesion.setTotalOtros(otros);
        sesion.setTotalGeneral(efectivo.add(otros));
        sesion.setCobrosConfirmados(confirmados);
        sesion.setCobrosPendientes(pendientes);
        sesion.setCobrosAnulados(anulados);
        sesion.setMontoSistema(sistema);
        sesion.setMontoDeclarado(declarado);
        sesion.setDiferencia(diferencia);
        sesion.setObservaciones(observaciones);
        return toDto(sesionRepository.save(sesion));
    }

    /** El efectivo son los cobros del metodo de fabrica {@code EFECTIVO}. */
    @SuppressWarnings("deprecation")
    private static boolean esEfectivo(AccountEntry e) {
        String codigo = e.getMetodoCodigo() != null
                ? e.getMetodoCodigo()
                : (e.getMetodo() == null ? null : e.getMetodo().name());
        return METODO_EFECTIVO.equals(codigo);
    }

    private static CajaSesion.Estado parseEstado(String estado) {
        String filtro = normalizar(estado);
        if (filtro == null || "todos".equals(filtro)) {
            return null;
        }
        try {
            return CajaSesion.Estado.valueOf(filtro);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private CajaSesionDto toDto(CajaSesion s) {
        String nombrePunto = consultorioRepository.findById(s.getConsultorioCodigo())
                .map(Consultorio::getNombre)
                .orElse(s.getConsultorioCodigo());
        return new CajaSesionDto(
                s.getId(),
                s.getConsultorioCodigo(),
                nombrePunto,
                s.getEstado() == null ? null : s.getEstado().name(),
                s.getMontoInicial(),
                s.getAbiertaPor(),
                FormatoUtil.fechaHora(s.getAbiertaAt()),
                s.getObservacionesApertura(),
                s.getCerradaPor(),
                FormatoUtil.fechaHora(s.getCerradaAt()),
                s.getTotalEfectivo(),
                s.getTotalOtros(),
                s.getTotalGeneral(),
                s.getCobrosConfirmados() == null ? 0 : s.getCobrosConfirmados(),
                s.getCobrosPendientes() == null ? 0 : s.getCobrosPendientes(),
                s.getCobrosAnulados() == null ? 0 : s.getCobrosAnulados(),
                s.getMontoSistema(),
                s.getMontoDeclarado(),
                s.getDiferencia(),
                s.getObservaciones());
    }

    private static Usuario usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Usuario usuario)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "SE REQUIERE INICIAR SESION PARA OPERAR LA CAJA");
        }
        return usuario;
    }

    private static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }
}
