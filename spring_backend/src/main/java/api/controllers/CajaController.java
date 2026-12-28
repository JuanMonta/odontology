package api.controllers;

import api.dto.CajaAperturaDto;
import api.dto.CajaCierreDto;
import api.dto.CajaPuntoDto;
import api.dto.CajaSesionDto;
import api.dto.CobroDto;
import api.services.CajaService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Caja de la clinica: puntos de cobro, sesion activa del usuario, historial
 * con arqueo, apertura (CAJA_ABRIR) y cierre (CAJA_CERRAR).
 *
 * <p>Las consultas son del ambito de cobros (COBROS_GESTIONAR); la apertura y
 * el cierre exigen sus permisos propios (ver SecurityConfig).
 */
@RestController
@RequestMapping("/api/v1/caja")
@RequiredArgsConstructor
public class CajaController {

    private final CajaService cajaService;

    @GetMapping("/puntos")
    public List<CajaPuntoDto> puntos() {
        return cajaService.puntos();
    }

    /** Sesion abierta del usuario autenticado (null si no tiene caja abierta). */
    @GetMapping("/activa")
    public CajaSesionDto activa() {
        return cajaService.activa();
    }

    @GetMapping
    public List<CajaSesionDto> list(
            @RequestParam(value = "desde", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(value = "hasta", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(value = "estado", required = false) String estado) {
        return cajaService.list(desde, hasta, estado);
    }

    @GetMapping("/{id}")
    public CajaSesionDto detail(@PathVariable Long id) {
        return cajaService.detail(id);
    }

    /** Recibos ligados a la sesion: con ellos se verifica el arqueo. */
    @GetMapping("/{id}/recibos")
    public List<CobroDto> recibos(@PathVariable Long id) {
        return cajaService.recibos(id);
    }

    @PostMapping("/abrir")
    public CajaSesionDto abrir(@RequestBody CajaAperturaDto draft) {
        return cajaService.abrir(draft);
    }

    @PostMapping("/{id}/cerrar")
    public CajaSesionDto cerrar(@PathVariable Long id, @RequestBody CajaCierreDto draft) {
        return cajaService.cerrar(id, draft);
    }
}
