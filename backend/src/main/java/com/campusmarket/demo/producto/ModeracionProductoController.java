package com.campusmarket.demo.producto;

import com.campusmarket.demo.sesion.RequiereSesion;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiereSesion(rol = "ADMIN")
public class ModeracionProductoController {
    private final ProductoService servicio;

    public ModeracionProductoController(ProductoService servicio) {
        this.servicio = servicio;
    }

    @PatchMapping("/admin/productos/{id}/estado")
    public ProductoService.ProductoResponse desactivar(@PathVariable Long id,
            @Valid @RequestBody ProductoController.CambiarEstadoRequest body) {
        return servicio.desactivarPorModeracion(id, body.estado());
    }
}
