package com.campusmarket.demo.producto;

import com.campusmarket.demo.catalogo.CatalogoException.*;
import com.campusmarket.demo.categoria.Categoria;
import com.campusmarket.demo.categoria.CategoriaRepository;
import com.campusmarket.demo.categoria.CategoriaService;
import com.campusmarket.demo.producto.ImagenStorageService.ArchivoGuardado;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.sesion.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProductoService {

    public static final int MAX_IMAGENES_POR_PRODUCTO = 5;
    private static final Set<String> ESTADOS_VALIDOS = Set.of(
            Producto.ESTADO_DISPONIBLE, Producto.ESTADO_INACTIVO, Producto.ESTADO_VENDIDO);

    public record ImagenDto(Long id, String url, String tipoMime, Long tamanoBytes) {
        static ImagenDto desde(ImagenProducto img) {
            return new ImagenDto(img.getId(), "/imagenes/" + img.getNombreArchivo(), img.getTipoMime(), img.getTamanoBytes());
        }
    }

    public record ProductoResponse(
            Long id, String titulo, String descripcion, BigDecimal precio, BigDecimal precioFinal,
            String estado, Long categoriaId, String categoriaNombre, Long vendedorId,
            String vendedorNombre, String imagenPrincipal, List<ImagenDto> imagenes, Instant fechaCreacion
    ) {}

    private final ProductoRepository productos;
    private final ImagenProductoRepository imagenes;
    private final CategoriaRepository categorias;
    private final CategoriaService categoriaService;
    private final UsuarioRepository usuarios;
    private final ImagenStorageService storage;

    public ProductoService(ProductoRepository productos, ImagenProductoRepository imagenes,
                           CategoriaRepository categorias, CategoriaService categoriaService,
                           UsuarioRepository usuarios, ImagenStorageService storage) {
        this.productos = productos;
        this.imagenes = imagenes;
        this.categorias = categorias;
        this.categoriaService = categoriaService;
        this.usuarios = usuarios;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public boolean esPropietario(Long productoId, Long usuarioId) {
        if (productoId == null || usuarioId == null) return false;
        return productos.findById(productoId).map(p -> p.getVendedorId().equals(usuarioId)).orElse(false);
    }

    @Transactional(readOnly = true)
    public Producto verificarPropietario(Long productoId, Usuario usuario) {
        Producto producto = productos.findById(productoId)
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));
        return exigirPropietario(producto, usuario);
    }

    private Producto exigirPropietario(Producto producto, Usuario usuario) {
        if (usuario == null || !producto.getVendedorId().equals(usuario.getId())) {
            throw new AccesoDenegado("No tienes permiso para modificar este producto");
        }
        return producto;
    }

    @Transactional
    public ProductoResponse crearConImagen(Usuario vendedor, String titulo, String descripcion,
                                           Long categoriaId, BigDecimal precio, MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) throw new IllegalArgumentException("La imagen principal es obligatoria");
        if (vendedor == null || !"ACTIVA".equals(vendedor.getEstado())) {
            throw new AccesoDenegado("Solo vendedores activos pueden publicar productos");
        }
        String tituloLimpio = validarTexto(titulo, "El título es obligatorio", 150, "El título no puede superar 150 caracteres");
        String descLimpia = validarTexto(descripcion, "La descripción es obligatoria", 10000, "La descripción es demasiado larga");
        BigDecimal precioValido = validarPrecio(precio);
        if (categoriaId == null) throw new IllegalArgumentException("La categoría es obligatoria");
        Categoria categoria = categoriaService.obtenerActiva(categoriaId);

        Producto guardado = productos.save(new Producto(
                vendedor.getId(), categoria.getId(), tituloLimpio, descLimpia, precioValido));
        guardarImagen(guardado.getId(), archivo);
        return obtenerPorId(guardado.getId(), vendedor);
    }

    @Transactional
    public ProductoResponse editar(Long productoId, Usuario vendedor, String titulo, String descripcion, Long categoriaId, BigDecimal precio) {
        Producto producto = verificarPropietario(productoId, vendedor);
        if (Producto.ESTADO_VENDIDO.equals(producto.getEstado())) {
            throw new ReglaNegocio("No se puede editar un producto marcado como vendido");
        }
        String tituloLimpio = validarTexto(titulo, "El título es obligatorio", 150, "El título no puede superar 150 caracteres");
        String descLimpia = validarTexto(descripcion, "La descripción es obligatoria", 10000, "La descripción es demasiado larga");
        BigDecimal precioValido = validarPrecio(precio);
        if (categoriaId == null) throw new IllegalArgumentException("La categoría es obligatoria");

        if (!categoriaId.equals(producto.getCategoriaId())) {
            categoriaService.obtenerActiva(categoriaId);
            producto.setCategoriaId(categoriaId);
        }
        producto.setTitulo(tituloLimpio);
        producto.setDescripcion(descLimpia);
        producto.setPrecio(precioValido);
        return enriquecerLista(List.of(productos.save(producto))).get(0);
    }
    @Transactional
    public ProductoResponse cambiarEstado(Long productoId, Usuario vendedor, String nuevoEstadoRaw) {
        Producto producto = verificarPropietario(productoId, vendedor);
        if (nuevoEstadoRaw == null || nuevoEstadoRaw.trim().isEmpty()) {
            throw new IllegalArgumentException("El estado es obligatorio");
        }
        String nuevoEstado = nuevoEstadoRaw.trim().toUpperCase();
        if (!ESTADOS_VALIDOS.contains(nuevoEstado)) {
            throw new IllegalArgumentException("Estado inválido. Valores permitidos: DISPONIBLE, INACTIVO, VENDIDO");
        }
        String actual = producto.getEstado();
        if (Producto.ESTADO_VENDIDO.equals(actual)) {
            throw new ReglaNegocio("Un producto vendido no puede cambiar de estado");
        }
        if (Producto.ESTADO_INACTIVO.equals(actual) && Producto.ESTADO_VENDIDO.equals(nuevoEstado)) {
            throw new ReglaNegocio("Un producto inactivo debe reactivarse antes de marcarse como vendido");
        }
        producto.setEstado(nuevoEstado);
        return enriquecerLista(List.of(productos.save(producto))).get(0);
    }

    @Transactional
    public ImagenDto agregarImagen(Long productoId, Usuario vendedor, MultipartFile archivo) {
        Producto producto = productos.buscarParaActualizar(productoId)
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));
        exigirPropietario(producto, vendedor);
        if (imagenes.findByProductoIdOrderByIdAsc(productoId).size() >= MAX_IMAGENES_POR_PRODUCTO) {
            throw new ReglaNegocio("Un producto no puede tener más de " + MAX_IMAGENES_POR_PRODUCTO + " imágenes");
        }
        return guardarImagen(productoId, archivo);
    }

    private ImagenDto guardarImagen(Long productoId, MultipartFile archivo) {
        ArchivoGuardado guardada = storage.guardar(archivo);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) storage.eliminarSiExiste(guardada.nombreArchivo());
            }
        });
        ImagenProducto entidad = imagenes.save(new ImagenProducto(
                productoId, guardada.nombreArchivo(), guardada.tipoMime(), guardada.tamanoBytes()));
        return ImagenDto.desde(entidad);
    }

    @Transactional
    public void eliminarImagen(Long productoId, Long imagenId, Usuario vendedor) {
        Producto producto = productos.buscarParaActualizar(productoId)
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));
        exigirPropietario(producto, vendedor);
        ImagenProducto imagen = imagenes.findById(imagenId)
                .orElseThrow(() -> new RecursoNoEncontrado("Imagen no encontrada"));
        if (!imagen.getProductoId().equals(productoId)) {
            throw new RecursoNoEncontrado("La imagen no pertenece a este producto");
        }
        if (imagenes.findByProductoIdOrderByIdAsc(productoId).size() <= 1) {
            throw new ReglaNegocio("El producto debe conservar al menos una imagen");
        }
        imagenes.delete(imagen);
        storage.eliminarSiExiste(imagen.getNombreArchivo());
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarDisponibles(Long categoriaId, String busqueda) {
        Set<Long> activasIds = categorias.findByActivaTrueOrderByNombreAsc().stream()
                .map(Categoria::getId).collect(Collectors.toSet());
        if (categoriaId != null && !activasIds.contains(categoriaId)) return List.of();
        String termino = (busqueda == null || busqueda.trim().isEmpty()) ? null : busqueda.trim().toLowerCase(Locale.ROOT);
        List<Producto> filtrados = productos.findByEstadoOrderByFechaCreacionDescIdDesc(Producto.ESTADO_DISPONIBLE).stream()
                .filter(p -> activasIds.contains(p.getCategoriaId()))
                .filter(p -> categoriaId == null || p.getCategoriaId().equals(categoriaId))
                .filter(p -> termino == null
                        || p.getTitulo().toLowerCase(Locale.ROOT).contains(termino)
                        || p.getDescripcion().toLowerCase(Locale.ROOT).contains(termino))
                .toList();
        return enriquecerLista(filtrados);
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarMios(Usuario vendedor) {
        if (vendedor == null) throw new AccesoDenegado("No autenticado");
        return enriquecerLista(productos.findByVendedorIdOrderByFechaCreacionDescIdDesc(vendedor.getId()));
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtenerPorId(Long id, Usuario usuarioActual) {
        Producto p = productos.findById(id).orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));
        boolean esDuenoOAdmin = usuarioActual != null
                && (p.getVendedorId().equals(usuarioActual.getId()) || "ADMIN".equals(usuarioActual.getRol()));
        if (Producto.ESTADO_INACTIVO.equals(p.getEstado()) && !esDuenoOAdmin) {
            throw new RecursoNoEncontrado("Producto no encontrado");
        }
        return enriquecerLista(List.of(p)).get(0);
    }

    public List<ProductoResponse> enriquecerLista(List<Producto> lista) {
        if (lista.isEmpty()) return List.of();
        Set<Long> catIds = lista.stream().map(Producto::getCategoriaId).collect(Collectors.toSet());
        Set<Long> vendIds = lista.stream().map(Producto::getVendedorId).collect(Collectors.toSet());
        List<Long> prodIds = lista.stream().map(Producto::getId).toList();
        Map<Long, String> nombresCat = categorias.findAllById(catIds).stream()
                .collect(Collectors.toMap(Categoria::getId, Categoria::getNombre));
        Map<Long, String> nombresVend = usuarios.findAllById(vendIds).stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
        Map<Long, List<ImagenDto>> imgsPorProd = imagenes.findByProductoIdInOrderByIdAsc(prodIds).stream()
                .collect(Collectors.groupingBy(ImagenProducto::getProductoId,
                        Collectors.mapping(ImagenDto::desde, Collectors.toList())));
        return lista.stream().map(p -> armarRespuesta(
                p, nombresCat.getOrDefault(p.getCategoriaId(), ""),
                nombresVend.getOrDefault(p.getVendedorId(), ""),
                imgsPorProd.getOrDefault(p.getId(), List.of()))).toList();
    }

    private ProductoResponse armarRespuesta(Producto p, String catNombre, String vendNombre, List<ImagenDto> imgs) {
        String principal = imgs.isEmpty() ? null : imgs.get(0).url();
        return new ProductoResponse(p.getId(), p.getTitulo(), p.getDescripcion(), p.getPrecio(), p.getPrecio(),
                p.getEstado(), p.getCategoriaId(), catNombre, p.getVendedorId(), vendNombre, principal, imgs, p.getFechaCreacion());
    }

    public static String validarTexto(String valor, String msgVacio, int maxLen, String msgLargo) {
        if (valor == null || valor.trim().isEmpty()) throw new IllegalArgumentException(msgVacio);
        String limpio = valor.trim();
        if (limpio.length() > maxLen) throw new IllegalArgumentException(msgLargo);
        return limpio;
    }

    public static BigDecimal validarPrecio(BigDecimal precio) {
        if (precio == null) throw new IllegalArgumentException("El precio es obligatorio");
        if (precio.compareTo(BigDecimal.ZERO) <= 0) throw new ReglaNegocio("El precio debe ser mayor que cero");
        return precio.setScale(2, RoundingMode.HALF_UP);
    }
}