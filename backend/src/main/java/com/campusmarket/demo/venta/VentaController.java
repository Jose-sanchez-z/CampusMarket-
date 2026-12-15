package com.campusmarket.demo.venta;

import com.campusmarket.demo.sesion.RequiereSesion;
import com.campusmarket.demo.api.CantidadEntera;
import tools.jackson.databind.annotation.JsonDeserialize;
import com.campusmarket.demo.sesion.SesionInterceptor;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.venta.VentaService.VentaCreada;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** HU-13 (S3-T10). El vendedor sale SIEMPRE de la sesión; el cliente indica comprador y cantidad. */
@RestController
@RequiereSesion
public class VentaController {

    public record VentaRequest(Long compradorId, @JsonDeserialize(using = CantidadEntera.class) Integer cantidad) {}

    private final VentaService servicio;

    public VentaController(VentaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/ventas/mis-compras")
    public List<VentaService.CompraDto> misCompras(HttpServletRequest req) {
        Usuario comprador = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return servicio.misCompras(comprador);
    }

    @PostMapping("/productos/{id}/venta")
    public ResponseEntity<VentaCreada> vender(@PathVariable Long id, @RequestBody VentaRequest body,
                                              HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return ResponseEntity.status(201).body(servicio.vender(id, vendedor, body.compradorId(), body.cantidad() == null ? 1 : body.cantidad()));
    }
}
