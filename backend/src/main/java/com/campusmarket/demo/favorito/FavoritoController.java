package com.campusmarket.demo.favorito;

import com.campusmarket.demo.sesion.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.sql.SQLException;
import java.util.List;
import java.util.function.Supplier;

import static com.campusmarket.demo.sesion.SesionInterceptor.ATTR_USUARIO;

@RestController
@RequestMapping("/favoritos")
@RequiereSesion
public class FavoritoController {
    private final FavoritoService servicio;

    public FavoritoController(FavoritoService servicio) { this.servicio = servicio; }

    public record Nombre(String nombre) {}
    public record Guardar(Long productoId, Long listaId) {}

    // Releer en una transacción nueva solo si otra alta ganó la carrera (SQLSTATE unique_violation).
    private <T> T conRelectura(Supplier<T> operacion) {
        try {
            return operacion.get();
        } catch (DataIntegrityViolationException e) {
            if (e.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState()))
                return operacion.get();
            throw e;
        }
    }

    @GetMapping("/listas")
    public List<FavoritoService.Lista> listar(@RequestAttribute(ATTR_USUARIO) Usuario usuario,
                                              @RequestParam(required = false) Long productoId) {
        return conRelectura(() -> servicio.listar(usuario.getId(), productoId));
    }

    @PostMapping("/listas")
    @ResponseStatus(HttpStatus.CREATED)
    public FavoritoService.Lista crear(@RequestAttribute(ATTR_USUARIO) Usuario usuario, @RequestBody Nombre datos) {
        return conRelectura(() -> servicio.crear(usuario.getId(), datos.nombre()));
    }

    @PatchMapping("/listas/{id}")
    public FavoritoService.Lista renombrar(@RequestAttribute(ATTR_USUARIO) Usuario usuario,
                                          @PathVariable Long id, @RequestBody Nombre datos) {
        return servicio.renombrar(usuario.getId(), id, datos.nombre());
    }

    @DeleteMapping("/listas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@RequestAttribute(ATTR_USUARIO) Usuario usuario, @PathVariable Long id) {
        servicio.eliminar(usuario.getId(), id);
    }

    @GetMapping("/listas/{id}/productos")
    public FavoritoService.Pagina productos(@RequestAttribute(ATTR_USUARIO) Usuario usuario, @PathVariable Long id,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "12") int tamano) {
        return servicio.productos(usuario.getId(), id, pagina, tamano);
    }

    @PostMapping("/productos")
    public ResponseEntity<FavoritoService.Alta> agregar(@RequestAttribute(ATTR_USUARIO) Usuario usuario,
                                                       @RequestBody Guardar datos) {
        var alta = conRelectura(() -> servicio.agregar(usuario, datos.listaId(), datos.productoId()));
        return ResponseEntity.status(alta.yaEstaba() ? HttpStatus.OK : HttpStatus.CREATED).body(alta);
    }

    @DeleteMapping("/listas/{listaId}/productos/{productoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitar(@RequestAttribute(ATTR_USUARIO) Usuario usuario,
                       @PathVariable Long listaId, @PathVariable Long productoId) {
        servicio.quitar(usuario.getId(), listaId, productoId);
    }

    @GetMapping("/ids")
    public FavoritoService.Ids ids(@RequestAttribute(ATTR_USUARIO) Usuario usuario) {
        return servicio.ids(usuario.getId());
    }
}
