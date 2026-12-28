package api.controllers;

import api.dto.MetodoPagoDraftDto;
import api.dto.MetodoPagoDto;
import api.services.MetodosPagoService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Catalogo de metodos de pago (Configuracion > Metodos de pago).
 * No hay DELETE a proposito: desactivar conserva los cobros historicos.
 */
@RestController
@RequestMapping("/api/v1/metodos-pago")
@RequiredArgsConstructor
public class MetodosPagoController {

    private final MetodosPagoService metodosPagoService;

    @GetMapping
    public List<MetodoPagoDto> list() {
        return metodosPagoService.list();
    }

    @GetMapping("/activos")
    public List<MetodoPagoDto> listActivos() {
        return metodosPagoService.listActivos();
    }

    @PostMapping
    public MetodoPagoDto add(@RequestBody MetodoPagoDraftDto draft) {
        return metodosPagoService.add(draft);
    }

    @PutMapping("/{code}")
    public MetodoPagoDto update(@PathVariable String code, @RequestBody MetodoPagoDraftDto draft) {
        return metodosPagoService.update(code, draft);
    }

    @PatchMapping("/{code}/toggle-status")
    public MetodoPagoDto toggleStatus(@PathVariable String code) {
        return metodosPagoService.toggleStatus(code);
    }
}
