package com.campusmarket.demo.interes;

import com.campusmarket.demo.interes.InteresService.InteresCreado;
import com.campusmarket.demo.interes.InteresService.ListaInteresados;
import com.campusmarket.demo.sesion.RequiereSesion;
import com.campusmarket.demo.sesion.SesionInterceptor;
import com.campusmarket.demo.sesion.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** HU-12 (S3-T09). El comprador sale SIEMPRE de la sesión: el cuerpo de la petición se ignora. */
@RestController
@RequestMapping("/productos/{id}/intereses")
@RequiereSesion
public class InteresController {

    private final InteresService servicio;

    public InteresController(InteresService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    public ResponseEntity<InteresCreado> registrar(@PathVariable Long id, HttpServletRequest req) {
        return ResponseEntity.status(201).body(servicio.registrar(id, usuarioActual(req)));
    }

    @GetMapping
    public ListaInteresados listar(@PathVariable Long id, HttpServletRequest req) {
        return servicio.listar(id, usuarioActual(req));
    }

    private static Usuario usuarioActual(HttpServletRequest req) {
        return (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
    }
}
