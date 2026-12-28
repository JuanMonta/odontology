package api.controllers;

import api.dto.CobroDto;
import api.services.CobrosService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Recibos de pago internos (pagina FACTURACION).
 * Solo lectura: las altas y anulaciones pasan por el modulo de pacientes.
 */
@RestController
@RequestMapping("/api/v1/cobros")
@RequiredArgsConstructor
public class CobrosController {

    private final CobrosService cobrosService;

    @GetMapping
    public List<CobroDto> list(
            @RequestParam(value = "desde", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(value = "hasta", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(value = "estado", required = false) String estado,
            @RequestParam(value = "q", required = false) String q) {
        return cobrosService.list(desde, hasta, estado, q);
    }
}
