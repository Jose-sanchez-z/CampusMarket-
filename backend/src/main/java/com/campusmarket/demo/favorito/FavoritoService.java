package com.campusmarket.demo.favorito;

import com.campusmarket.demo.catalogo.CatalogoException.*;
import com.campusmarket.demo.producto.*;
import com.campusmarket.demo.sesion.*;
import com.campusmarket.demo.venta.ReputacionDto;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class FavoritoService {
    private final ListaFavoritosRepository listas;
    private final FavoritoRepository favoritos;
    private final UsuarioRepository usuarios;
    private final ProductoRepository productos;
    private final ProductoService catalogo;

    public FavoritoService(ListaFavoritosRepository listas, FavoritoRepository favoritos,
                           UsuarioRepository usuarios, ProductoRepository productos, ProductoService catalogo) {
        this.listas = listas;
        this.favoritos = favoritos;
        this.usuarios = usuarios;
        this.productos = productos;
        this.catalogo = catalogo;
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Lista(Long id, String nombre, boolean predeterminada, long cantidad, Boolean contieneProducto) {}
    public record Alta(Long listaId, Long productoId, boolean yaEstaba) {}
    public record Ids(List<Long> productoIds) {}
    public record Pagina(List<Tarjeta> contenido, int pagina, int tamano, long totalElementos, int totalPaginas, boolean ultima) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Tarjeta(Long id, String titulo, String imagen, boolean disponible, Instant fechaAgregado,
                          String descripcion, BigDecimal precio, BigDecimal precioBase, Integer descuento,
                          String categoriaNombre, Integer cantidad, ReputacionDto vendedorReputacion) {
        static Tarjeta desde(ProductoService.ProductoResponse p, Instant fecha) {
            // Una publicación retirada conserva solo la referencia necesaria para reconocerla y quitarla.
            if (!Producto.ESTADO_DISPONIBLE.equals(p.estado())) {
                return new Tarjeta(p.id(), p.titulo(), p.imagenPrincipal(), false, fecha,
                        null, null, null, null, null, null, null);
            }
            return new Tarjeta(p.id(), p.titulo(), p.imagenPrincipal(), true, fecha,
                    p.descripcion(), p.precioFinal(), p.precio(), p.descuentoPorcentaje() == null ? 0 : p.descuentoPorcentaje(),
                    p.categoriaNombre(), p.cantidad(), p.vendedorReputacion());
        }
    }

    // El bloqueo del usuario serializa la primera creación y el límite de listas incluso sin filas previas.
    private ListaFavoritos asegurarPredeterminada(Long usuarioId) {
        usuarios.findForUpdateById(usuarioId).orElseThrow(() -> new AccesoDenegado("Sesión no válida"));
        return listas.findByUsuarioIdAndPredeterminadaTrue(usuarioId)
                .orElseGet(() -> listas.saveAndFlush(new ListaFavoritos(usuarioId, "Favoritos", true)));
    }

    public List<Lista> listar(Long usuarioId, Long productoId) {
        asegurarPredeterminada(usuarioId);
        return listas.resumen(usuarioId, productoId).stream().map(l ->
                new Lista(l.getId(), l.getNombre(), l.getPredeterminada(), l.getCantidad(),
                        productoId == null ? null : l.getCoincidencias() > 0)).toList();
    }

    private String validarNombre(Long usuarioId, String nombre, Long actual) {
        String valor = nombre == null ? "" : nombre.strip();
        if (valor.isBlank() || valor.codePointCount(0, valor.length()) > 40)
            throw new ReglaNegocio("NOMBRE_INVALIDO", "El nombre debe tener entre 1 y 40 caracteres");
        if (listas.findByUsuarioIdAndNombreIgnoreCase(usuarioId, valor)
                .filter(l -> !l.getId().equals(actual)).isPresent())
            throw new Conflicto("LISTA_DUPLICADA", "Ya tienes una lista con ese nombre");
        return valor;
    }

    public Lista crear(Long usuarioId, String nombre) {
        asegurarPredeterminada(usuarioId);
        String valor = validarNombre(usuarioId, nombre, null);
        if (listas.countByUsuarioId(usuarioId) >= 10)
            throw new ReglaNegocio("LIMITE_LISTAS", "Puedes tener hasta 10 listas, incluida Favoritos");
        var lista = listas.save(new ListaFavoritos(usuarioId, valor, false));
        return new Lista(lista.getId(), valor, false, 0, null);
    }

    private RecursoNoEncontrado listaAusente() {
        return new RecursoNoEncontrado("Lista no encontrada");
    }

    private ListaFavoritos bloquear(Long usuarioId, Long id) {
        return listas.findByIdAndUsuarioId(id, usuarioId).orElseThrow(this::listaAusente);
    }

    private ListaFavoritos editable(Long usuarioId, Long id) {
        var lista = bloquear(usuarioId, id);
        if (lista.isPredeterminada())
            throw new ReglaNegocio("LISTA_PREDETERMINADA", "No puedes renombrar ni eliminar la lista Favoritos");
        return lista;
    }

    public Lista renombrar(Long usuarioId, Long id, String nombre) {
        asegurarPredeterminada(usuarioId);
        var lista = editable(usuarioId, id);
        lista.renombrar(validarNombre(usuarioId, nombre, id));
        return new Lista(id, lista.getNombre(), false, favoritos.countByListaId(id), null);
    }

    public void eliminar(Long usuarioId, Long id) {
        var lista = editable(usuarioId, id);
        favoritos.vaciar(id);
        listas.delete(lista);
    }

    public Alta agregar(Usuario usuario, Long listaId, Long productoId) {
        if (!"ACTIVA".equals(usuario.getEstado())) throw new AccesoDenegado("Se requiere una cuenta activa");
        Long usuarioId = usuario.getId();
        Long id = listaId == null ? asegurarPredeterminada(usuarioId).getId() : listaId;
        // Contar e insertar con la misma fila de lista bloqueada evita sobrepasar el cupo.
        bloquear(usuarioId, id);
        if (productoId == null) throw new ReglaNegocio("Debes indicar el producto");
        var producto = productos.buscarParaActualizar(productoId)
                .filter(p -> Producto.ESTADO_DISPONIBLE.equals(p.getEstado()))
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));
        if (usuarioId.equals(producto.getVendedorId()))
            throw new ReglaNegocio("FAVORITO_PROPIO", "No puedes guardar tus propias publicaciones");
        if (favoritos.existsByListaIdAndProductoId(id, productoId)) return new Alta(id, productoId, true);
        if (favoritos.countByListaId(id) >= 100)
            throw new ReglaNegocio("LIMITE_FAVORITOS", "Puedes guardar hasta 100 productos por lista");
        favoritos.saveAndFlush(new Favorito(id, productoId));
        return new Alta(id, productoId, false);
    }

    public void quitar(Long usuarioId, Long listaId, Long productoId) {
        bloquear(usuarioId, listaId);
        favoritos.quitar(listaId, productoId);
    }

    @Transactional(readOnly = true)
    public Ids ids(Long usuarioId) {
        return new Ids(favoritos.ids(usuarioId, PageRequest.of(0, 1000)));
    }

    @Transactional(readOnly = true)
    public Pagina productos(Long usuarioId, Long listaId, int pagina, int tamano) {
        if (!listas.existsByIdAndUsuarioId(listaId, usuarioId)) throw listaAusente();
        if (pagina < 0 || tamano < 1 || tamano > ProductoService.TAMANO_PAGINA_MAXIMO)
            throw new ReglaNegocio("Página o tamaño de página inválidos");
        var lote = favoritos.findByListaIdOrderByFechaAgregadoDescIdDesc(listaId, PageRequest.of(pagina, tamano));
        var ids = lote.stream().map(Favorito::getProductoId).toList();
        var porId = catalogo.enriquecerLista(productos.findAllById(ids)).stream()
                .collect(Collectors.toMap(ProductoService.ProductoResponse::id, Function.identity()));
        var contenido = lote.stream().filter(f -> porId.containsKey(f.getProductoId()))
                .map(f -> Tarjeta.desde(porId.get(f.getProductoId()), f.getFechaAgregado())).toList();
        return new Pagina(contenido, pagina, tamano, lote.getTotalElements(), lote.getTotalPages(), lote.isLast());
    }
}
