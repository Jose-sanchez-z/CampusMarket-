package com.campusmarket.demo.producto;

import com.campusmarket.demo.producto.ProductoService.ImagenDto;
import com.campusmarket.demo.producto.ProductoService.ProductoResponse;
import com.campusmarket.demo.sesion.RequiereSesion;
import com.campusmarket.demo.sesion.SesionInterceptor;
import com.campusmarket.demo.sesion.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/productos")
public class ProductoController {

    public record ProductoRequest(
            @NotBlank(message = "El título es obligatorio")
            @Size(max = 150, message = "El título no puede superar 150 caracteres")
            String titulo,
            @NotBlank(message = "La descripción es obligatoria")
            String descripcion,
            @NotNull(message = "La categoría es obligatoria")
            Long categoriaId,
            @NotNull(message = "El precio es obligatorio")
            @DecimalMin(value = "0.01", message = "El precio debe ser mayor que cero")
            BigDecimal precio
    ) {}

    public record CambiarEstadoRequest(
            @NotBlank(message = "El estado es obligatorio")
            String estado
    ) {}

    private final ProductoService servicio;

    public ProductoController(ProductoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<ProductoResponse> listarCatalogo(
            @RequestParam(value = "categoria", required = false) Long categoriaId,
            @RequestParam(value = "busqueda", required = false) String busqueda) {
        return servicio.listarDisponibles(categoriaId, busqueda);
    }

    @RequiereSesion
    @GetMapping("/mios")
    public List<ProductoResponse> listarMios(HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return servicio.listarMios(vendedor);
    }

    @GetMapping("/{id}")
    public ProductoResponse detalle(@PathVariable Long id, HttpServletRequest req) {
        Usuario usuarioActual = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return servicio.obtenerPorId(id, usuarioActual);
    }

    @RequiereSesion
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductoResponse> publicar(@Valid @RequestPart("producto") ProductoRequest body,
                                                     @RequestPart(value = "archivo", required = false) MultipartFile archivo,
                                                     HttpServletRequest req) {
        if (archivo == null || archivo.isEmpty()) {
            throw new IllegalArgumentException("La imagen principal es obligatoria");
        }
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        ProductoResponse creado = servicio.crearConImagen(
                vendedor, body.titulo(), body.descripcion(), body.categoriaId(), body.precio(), archivo);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @RequiereSesion
    @PutMapping("/{id}")
    public ProductoResponse editar(@PathVariable Long id,
                                   @Valid @RequestBody ProductoRequest body,
                                   HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return servicio.editar(id, vendedor, body.titulo(), body.descripcion(), body.categoriaId(), body.precio());
    }

    @RequiereSesion
    @PatchMapping("/{id}/estado")
    public ProductoResponse cambiarEstado(@PathVariable Long id,
                                          @Valid @RequestBody CambiarEstadoRequest body,
                                          HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return servicio.cambiarEstado(id, vendedor, body.estado());
    }

    @RequiereSesion
    @PostMapping(value = "/{id}/imagenes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImagenDto> subirImagen(@PathVariable Long id,
                                                 @RequestPart("archivo") MultipartFile archivo,
                                                 HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        ImagenDto creada = servicio.agregarImagen(id, vendedor, archivo);
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }

    @RequiereSesion
    @DeleteMapping("/{id}/imagenes/{imagenId}")
    public ResponseEntity<Void> eliminarImagen(@PathVariable Long id,
                                               @PathVariable Long imagenId,
                                               HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        servicio.eliminarImagen(id, imagenId, vendedor);
        return ResponseEntity.noContent().build();
    }
}