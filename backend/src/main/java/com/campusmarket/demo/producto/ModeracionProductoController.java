package com.campusmarket.demo.producto;

import com.campusmarket.demo.sesion.RequiereSesion;
import com.campusmarket.demo.sesion.SesionInterceptor;
import com.campusmarket.demo.sesion.Usuario;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiereSesion(rol = "ADMIN")
public class ModeracionProductoController {
    private final ProductoService servicio;

    private final CaducidadService caducidad;

    @PostMapping("/admin/productos/caducidad/ejecutar")
    public CaducidadService.Resultado ejecutarCaducidad() {
        return caducidad.ejecutar();
    }

    public ModeracionProductoController(ProductoService servicio, CaducidadService caducidad) {
        this.caducidad = caducidad;
        this.servicio = servicio;
    }

    public record EstadoModeracion(String estado, String motivo) {}

    @GetMapping("/admin/productos")
    public ProductoService.CatalogoPaginadoResponse listar(@RequestParam(required = false) String busqueda,
            @RequestParam(required = false) String estado, @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "15") int tamano) {
        return servicio.listarParaModeracion(busqueda, estado, pagina, tamano);
    }

    @PatchMapping("/admin/productos/{id}/estado")
    public ProductoService.ProductoResponse moderar(@PathVariable Long id,
            @RequestBody EstadoModeracion body, @RequestAttribute(SesionInterceptor.ATTR_USUARIO) Usuario admin) {
        return servicio.moderar(id, body.estado(), body.motivo(), admin.getId());
    }
}
