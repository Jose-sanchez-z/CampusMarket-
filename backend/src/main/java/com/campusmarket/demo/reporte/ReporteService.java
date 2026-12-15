package com.campusmarket.demo.reporte;

import com.campusmarket.demo.catalogo.CatalogoException.*;
import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.producto.ProductoRepository;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.sesion.UsuarioRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

@Service
public class ReporteService {
    private static final Set<String> MOTIVOS = Set.of("SPAM", "FRAUDE", "INFORMACION_FALSA",
            "CONTENIDO_INAPROPIADO", "PRODUCTO_PROHIBIDO", "OTRO");
    private static final Set<String> RESOLUCIONES = Set.of("ATENDIDO", "DESCARTADO");
    private final ReporteRepository reportes;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;

    public ReporteService(ReporteRepository reportes, ProductoRepository productos, UsuarioRepository usuarios) {
        this.reportes = reportes;
        this.productos = productos;
        this.usuarios = usuarios;
    }

    public record Resultado(Long id, String estado) {}
    public record Pagina(List<ReporteRepository.Fila> contenido, int pagina, int tamano, long totalElementos, int totalPaginas) {}

    @Transactional
    public Resultado crear(Long id, Usuario usuario, String motivo, String descripcion) {
        if (motivo == null || !MOTIVOS.contains(motivo))
            throw new ReglaNegocio("MOTIVO_INVALIDO", "Selecciona un motivo válido");
        if (descripcion != null && descripcion.length() > 500)
            throw new ReglaNegocio("DESCRIPCION_INVALIDA", "La descripción admite hasta 500 caracteres");
        if ("OTRO".equals(motivo) && (descripcion == null || descripcion.isBlank()))
            throw new ReglaNegocio("DESCRIPCION_INVALIDA", "Describe el motivo del reporte");

        // Serializa el cupo por cuenta y la recepción con ventas y moderación del mismo artículo.
        Long autor = usuarios.findForUpdateById(usuario.getId()).filter(u -> "ACTIVA".equals(u.getEstado()))
                .orElseThrow(() -> new AccesoDenegado("Necesitas una cuenta activa")).getId();
        Producto producto = productos.buscarParaActualizar(id)
                .filter(p -> Producto.ESTADO_DISPONIBLE.equals(p.getEstado()))
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));
        if (producto.getVendedorId().equals(autor))
            throw new ReglaNegocio("REPORTE_PROPIO", "No puedes reportar tu propia publicación");
        if (reportes.existsByProductoIdAndReportanteId(id, autor))
            throw new Conflicto("REPORTE_DUPLICADO", "Ya reportaste esta publicación");
        if (reportes.countByReportanteIdAndFechaCreacionAfter(autor, Instant.now().minus(1, ChronoUnit.DAYS)) >= 10)
            throw new ReglaNegocio("LIMITE_REPORTES", "Puedes enviar hasta 10 reportes en 24 horas");
        Reporte reporte = reportes.save(new Reporte(id, autor, motivo, descripcion == null ? null : descripcion.strip()));
        return new Resultado(reporte.getId(), reporte.getEstado());
    }

    @Transactional(readOnly = true)
    public Pagina listar(Long admin, String estado, int pagina, int tamano) {
        if (!"PENDIENTE".equals(estado) && !RESOLUCIONES.contains(estado))
            throw new ReglaNegocio("ESTADO_INVALIDO", "Selecciona un estado de reporte válido");
        if (pagina < 0 || tamano < 1 || tamano > 48 || (long) pagina * tamano > Integer.MAX_VALUE)
            throw new ReglaNegocio("PAGINACION_INVALIDA", "Usa una página desde 0 y un tamaño entre 1 y 48");
        var filas = reportes.listar(estado, admin, PageRequest.of(pagina, tamano));
        return new Pagina(filas.getContent(), pagina, tamano, filas.getTotalElements(), filas.getTotalPages());
    }

    @Transactional
    public Resultado resolver(Long id, Long admin, String estado, String nota) {
        if (estado == null || !RESOLUCIONES.contains(estado))
            throw new ReglaNegocio("ESTADO_INVALIDO", "Usa ATENDIDO o DESCARTADO");
        if (nota != null && nota.length() > 300)
            throw new ReglaNegocio("NOTA_INVALIDA", "La nota admite hasta 300 caracteres");
        var reporte = reportes.bloquear(id, admin)
                .orElseThrow(() -> new RecursoNoEncontrado("Reporte no encontrado"));
        if (!"PENDIENTE".equals(reporte.getEstado()))
            throw new Conflicto("REPORTE_RESUELTO", "El reporte ya fue resuelto");
        reporte.resolver(estado, nota == null ? null : nota.strip(), admin);
        return new Resultado(id, estado);
    }
}
