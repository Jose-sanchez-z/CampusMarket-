package com.campusmarket.demo.producto;

import com.campusmarket.demo.producto.ProductoService.CatalogoPaginadoResponse;
import com.campusmarket.demo.producto.ProductoService.ImagenDto;
import com.campusmarket.demo.producto.ProductoService.ProductoDetalleResponse;
import com.campusmarket.demo.producto.ProductoService.ProductoResponse;
import com.campusmarket.demo.sesion.RequiereSesion;
import com.campusmarket.demo.api.CantidadEntera;
import tools.jackson.databind.annotation.JsonDeserialize;
import com.campusmarket.demo.sesion.SesionInterceptor;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.venta.VentaRepository.Compra;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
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
            @NotBlank(message = "El tÃ­tulo es obligatorio")
            @Size(max = 150, message = "El tÃ­tulo no puede superar 150 caracteres")
            String titulo,
            @NotBlank(message = "La descripciÃ³n es obligatoria")
            String descripcion,
            @NotNull(message = "La categorÃ­a es obligatoria")
            Long categoriaId,
            @NotNull(message = "El precio es obligatorio")
            @DecimalMin(value = "0.01", message = "El precio debe ser mayor que cero")
            BigDecimal precio,
            @NotNull(message = "La cantidad es obligatoria")
            @Min(value = 1, message = "La cantidad debe ser al menos 1")
            @Max(value = 999, message = "La cantidad no puede superar 999")
            @JsonDeserialize(using = CantidadEntera.class) Integer cantidad,
            @Pattern(regexp = "NUEVO|USADO", message = "La condición debe ser NUEVO o USADO")
            String condicion
    ) {}

    public record CambiarEstadoRequest(
            @NotBlank(message = "El estado es obligatorio")
            String estado
    ) {}

    public record DescuentoRequest(Integer porcentaje) {}

    private final ProductoService servicio;

    public ProductoController(ProductoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public CatalogoPaginadoResponse listarCatalogo(
            @RequestParam(value = "categoria", required = false) Long categoriaId,
            @RequestParam(value = "busqueda", required = false) String busqueda,
            @RequestParam(value = "precioMin", required = false) BigDecimal precioMin,
            @RequestParam(value = "precioMax", required = false) BigDecimal precioMax,
            @RequestParam(value = "pagina", defaultValue = "0") int pagina,
            @RequestParam(value = "tamano", defaultValue = "12") int tamano) {
        return servicio.listarDisponiblesPaginado(categoriaId, busqueda, precioMin, precioMax, pagina, tamano);
    }

    @RequiereSesion
    @GetMapping("/compras")
    public List<Compra> listarCompras(HttpServletRequest req) {
        Usuario comprador = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return servicio.listarCompras(comprador);
    }

    @RequiereSesion
    @GetMapping("/mios")
    public List<ProductoResponse> listarMios(HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return servicio.listarMios(vendedor);
    }

    @GetMapping("/{id}")
    public ProductoDetalleResponse detalle(@PathVariable Long id, HttpServletRequest req) {
        Usuario usuarioActual = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return servicio.obtenerDetallePorId(id, usuarioActual);
    }

    @RequiereSesion
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductoResponse> publicar(@Valid @RequestPart("producto") ProductoRequest body,
                                                     @RequestPart(value = "archivo", required = false) List<MultipartFile> archivos,
                                                     HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        ProductoResponse creado = servicio.crearConImagenes(
                vendedor, body.titulo(), body.descripcion(), body.categoriaId(), body.precio(), body.cantidad(), body.condicion(), archivos);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @RequiereSesion
    @PutMapping("/{id}")
    public ProductoResponse editar(@PathVariable Long id,
                                   @Valid @RequestBody ProductoRequest body,
                                   HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return servicio.editar(id, vendedor, body.titulo(), body.descripcion(), body.categoriaId(), body.precio(), body.cantidad(), body.condicion());
    }

    @RequiereSesion
    @PostMapping("/{id}/renovar")
    public ProductoResponse renovar(@PathVariable Long id, @RequestAttribute(SesionInterceptor.ATTR_USUARIO) Usuario vendedor) {
        return servicio.renovar(id, vendedor);
    }

    @RequiereSesion
    @PatchMapping("/{id}/estado")
    public ProductoResponse cambiarEstado(@PathVariable Long id,
                                          @Valid @RequestBody CambiarEstadoRequest body,
                                          HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return servicio.cambiarEstado(id, vendedor, body.estado());
    }

    /** Aplica o actualiza descuento porcentual (1-99%) sin modificar el precio base en BD (S3-T11). */
    @RequiereSesion
    @PutMapping("/{id}/descuento")
    public ProductoResponse aplicarDescuento(@PathVariable Long id,
                                             @RequestBody(required = false) DescuentoRequest body,
                                             HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        Integer porcentaje = body != null ? body.porcentaje() : null;
        return servicio.aplicarDescuento(id, vendedor, porcentaje);
    }

    /** Retira el descuento vigente del producto (S3-T11). */
    @RequiereSesion
    @DeleteMapping("/{id}/descuento")
    public ResponseEntity<Void> eliminarDescuento(@PathVariable Long id, HttpServletRequest req) {
        Usuario vendedor = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        servicio.eliminarDescuento(id, vendedor);
        return ResponseEntity.noContent().build();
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