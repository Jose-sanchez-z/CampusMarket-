package com.campusmarket.demo.venta;

import com.campusmarket.demo.catalogo.CatalogoException.*;
import com.campusmarket.demo.sesion.Usuario;
import org.springframework.stereotype.Service;
import org.springframework.dao.DataIntegrityViolationException;
import java.sql.SQLException;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

/** Lógica de calificación única de una venta por su comprador (HU-14 / S3-T12). */
@Service
public class CalificacionService {

    public record CalificacionResponse(
            Long id,
            Long ventaId,
            Integer estrellas,
            String comentario,
            Instant fechaCreacion
    ) {}

    private final VentaRepository ventas;
    private final CalificacionRepository calificaciones;

    public CalificacionService(VentaRepository ventas, CalificacionRepository calificaciones) {
        this.ventas = ventas;
        this.calificaciones = calificaciones;
    }

    @Transactional
    public CalificacionResponse calificar(Long ventaId, Usuario comprador, Integer estrellas, String comentarioRaw) {
        if (comprador == null) {
            throw new AccesoDenegado("No autenticado");
        }
        Venta venta = ventas.findById(ventaId)
                .orElseThrow(() -> new RecursoNoEncontrado("VENTA_NO_ENCONTRADA", "Venta no encontrada"));

        if (!venta.getCompradorId().equals(comprador.getId())) {
            throw new AccesoDenegado("Solo el comprador de esta venta puede calificarla");
        }
        if (calificaciones.existsByVentaId(ventaId)) {
            throw new Conflicto("CALIFICACION_DUPLICADA", "Esta venta ya fue calificada");
        }
        if (estrellas == null || estrellas < 1 || estrellas > 5) {
            throw new ReglaNegocio("ESTRELLAS_INVALIDAS", "La calificación debe ser un entero entre 1 y 5");
        }

        String comentario = null;
        if (comentarioRaw != null && !comentarioRaw.trim().isEmpty()) {
            comentario = comentarioRaw.trim();
            if (comentario.length() > 500) {
                throw new ReglaNegocio("COMENTARIO_MUY_LARGO", "El comentario no puede superar 500 caracteres");
            }
        }

        Calificacion guardada;
        try {
            guardada = calificaciones.saveAndFlush(new Calificacion(ventaId, estrellas.shortValue(), comentario));
        } catch (DataIntegrityViolationException e) {
            if (e.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw new Conflicto("CALIFICACION_DUPLICADA", "Esta venta ya fue calificada");
            }
            throw e;
        }
        return new CalificacionResponse(
                guardada.getId(),
                guardada.getVentaId(),
                guardada.getEstrellas().intValue(),
                guardada.getComentario(),
                guardada.getFechaCreacion()
        );
    }
}