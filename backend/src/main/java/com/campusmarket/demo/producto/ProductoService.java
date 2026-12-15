package com.campusmarket.demo.producto;

import com.campusmarket.demo.catalogo.CatalogoException.*;
import com.campusmarket.demo.categoria.Categoria;
import com.campusmarket.demo.categoria.CategoriaRepository;
import com.campusmarket.demo.categoria.CategoriaService;
import com.campusmarket.demo.perfil.Contacto;
import com.campusmarket.demo.perfil.ContactoRepository;
import com.campusmarket.demo.producto.ImagenStorageService.ArchivoGuardado;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.reporte.ReporteRepository;
import com.campusmarket.demo.sesion.UsuarioRepository;
import com.campusmarket.demo.venta.Calificacion;
import com.campusmarket.demo.venta.CalificacionRepository;
import com.campusmarket.demo.interes.InteresRepository;
import com.campusmarket.demo.venta.VentaRepository;
import com.campusmarket.demo.venta.ReputacionDto;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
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
    public static final int TAMANO_PAGINA_DEFECTO = 12;
    public static final int TAMANO_PAGINA_MAXIMO = 48;
    private static final BigDecimal CIEN = new BigDecimal("100");

    private static final Set<String> ESTADOS_VALIDOS = Set.of(
            Producto.ESTADO_DISPONIBLE, Producto.ESTADO_INACTIVO, Producto.ESTADO_VENDIDO);

    public record ImagenDto(Long id, String url, String tipoMime, Long tamanoBytes) {
        static ImagenDto desde(ImagenProducto img) {
            return new ImagenDto(img.getId(), ImagenStorageService.urlImagen(img.getNombreArchivo()), img.getTipoMime(), img.getTamanoBytes());
        }
    }

    public record ContactoPublicoDto(Long id, String tipo, String valor) {
        static ContactoPublicoDto desde(Contacto c) {
            return new ContactoPublicoDto(c.getId(), c.getTipo(), c.getValor());
        }
    }

    @Transactional(readOnly = true)
    public List<VentaRepository.Compra> listarCompras(Usuario comprador) {
        return ventas.listarCompras(comprador.getId());
    }

    public record MiVentaDto(Long id, Instant fecha, int cantidad, boolean calificada, Integer estrellas, String comentario) {}

    public record ProductoResponse(
            Long id, String titulo, String descripcion, int cantidad, String condicion, BigDecimal precio, BigDecimal precioFinal,
            Integer descuentoPorcentaje, String estado, boolean moderado, Long categoriaId, String categoriaNombre,
            Long vendedorId, String vendedorNombre, String imagenPrincipal, List<ImagenDto> imagenes,
            Instant fechaCreacion, ReputacionDto vendedorReputacion, boolean caducado, Instant fechaCaducidad
    ) {}

    public record ProductoDetalleResponse(
            Long id, String titulo, String descripcion, int cantidad, String condicion, BigDecimal precio, BigDecimal precioFinal,
            Integer descuentoPorcentaje, String estado, boolean moderado, Long categoriaId, String categoriaNombre,
            Long vendedorId, String vendedorNombre, String imagenPrincipal, List<ImagenDto> imagenes,
            Instant fechaCreacion, String vendedorFotoUrl, List<ContactoPublicoDto> contactosPublicos,
            boolean esPropietario, boolean yaMostreInteres, MiVentaDto miVenta, ReputacionDto vendedorReputacion,
            boolean caducado, Instant fechaCaducidad
    ) {}

    public record CatalogoPaginadoResponse(
            List<ProductoResponse> contenido, int pagina, int tamano,
            long totalElementos, int totalPaginas, boolean ultima
    ) {}

    private final ProductoRepository productos;
    private final DescuentoRepository descuentos;
    private final ImagenProductoRepository imagenes;
    private final CategoriaRepository categorias;
    private final CategoriaService categoriaService;
    private final UsuarioRepository usuarios;
    private final ImagenStorageService storage;
    private final ContactoRepository contactos;
    private final InteresRepository intereses;
    private final VentaRepository ventas;
    private final CaducidadService caducidad;
    private final ReporteRepository reportes;
    private final CalificacionRepository calificaciones;

    public ProductoService(ProductoRepository productos, DescuentoRepository descuentos,
                           ImagenProductoRepository imagenes, CategoriaRepository categorias,
                           CategoriaService categoriaService, UsuarioRepository usuarios,
                           ImagenStorageService storage, ContactoRepository contactos,
                           InteresRepository intereses, VentaRepository ventas,
                           CalificacionRepository calificaciones, ReporteRepository reportes, CaducidadService caducidad) {
        this.caducidad = caducidad;
        this.reportes = reportes;
        this.productos = productos;
        this.descuentos = descuentos;
        this.imagenes = imagenes;
        this.categorias = categorias;
        this.categoriaService = categoriaService;
        this.usuarios = usuarios;
        this.storage = storage;
        this.contactos = contactos;
        this.intereses = intereses;
        this.ventas = ventas;
        this.calificaciones = calificaciones;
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

    private Producto exigirDuenoOcultandoAjenos(Long productoId, Usuario usuario) {
        Producto producto = productos.buscarParaActualizar(productoId)
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));
        if (usuario == null || !producto.getVendedorId().equals(usuario.getId())) {
            throw new RecursoNoEncontrado("Producto no encontrado");
        }
        return producto;
    }

    private Producto exigirPropietario(Producto producto, Usuario usuario) {
        if (usuario == null || !producto.getVendedorId().equals(usuario.getId())) {
            throw new AccesoDenegado("No tienes permiso para modificar este producto");
        }
        return producto;
    }
    @Transactional
    public ProductoResponse crearConImagenes(Usuario vendedor, String titulo, String descripcion,
                                           Long categoriaId, BigDecimal precio, Integer cantidad, String condicion, List<MultipartFile> archivos) {
        if (archivos == null || archivos.isEmpty() || archivos.get(0).isEmpty()) throw new IllegalArgumentException("La imagen principal es obligatoria");
        validarLimite(archivos.size());
        if (vendedor == null || !"ACTIVA".equals(vendedor.getEstado())) {
            throw new AccesoDenegado("Solo vendedores activos pueden publicar productos");
        }
        String tituloLimpio = validarTexto(titulo, "El título es obligatorio", 150, "El título no puede superar 150 caracteres");
        String descLimpia = validarTexto(descripcion, "La descripción es obligatoria", 10000, "La descripción es demasiado larga");
        BigDecimal precioValido = validarPrecio(precio);
        if (categoriaId == null) throw new IllegalArgumentException("La categoría es obligatoria");
        Categoria categoria = categoriaService.obtenerActiva(categoriaId);

        Producto nuevo = new Producto(
                vendedor.getId(), categoria.getId(), tituloLimpio, descLimpia, precioValido);
        nuevo.setCantidad(validarCantidad(cantidad));
        nuevo.setCondicion(condicion);
        Producto guardado = productos.save(nuevo);
        for (MultipartFile archivo : archivos) guardarImagen(guardado.getId(), archivo);
        return obtenerPorId(guardado.getId(), vendedor);
    }

    @Transactional
    public ProductoResponse editar(Long productoId, Usuario vendedor, String titulo, String descripcion, Long categoriaId, BigDecimal precio, Integer cantidad, String condicion) {
        Producto producto = exigirPropietario(bloquearProducto(productoId), vendedor);
        if (Producto.ESTADO_VENDIDO.equals(producto.getEstado())) {
            throw new ReglaNegocio("PRODUCTO_YA_VENDIDO", "No se puede editar un producto marcado como vendido");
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
        producto.setCantidad(validarCantidad(cantidad));
        // Conservar la condición si un cliente anterior omite el campo.
        if (condicion != null) producto.setCondicion(condicion);
        producto.registrarMovimiento();
        return respuestaPropia(producto);
    }

    private ProductoResponse respuestaPropia(Producto producto) {
        return enriquecerLista(List.of(producto), producto.getVendedorId()).get(0);
    }

    @Transactional
    public ProductoResponse renovar(Long id, Usuario vendedor) {
        Producto producto = exigirPropietario(bloquearProducto(id), vendedor);
        if (producto.isModerado())
            throw new ReglaNegocio("PRODUCTO_MODERADO", "Solo un administrador puede reactivar esta publicación");
        if (Producto.ESTADO_VENDIDO.equals(producto.getEstado()))
            throw new ReglaNegocio("PRODUCTO_YA_VENDIDO", "No se puede renovar un producto vendido");
        if (!producto.isCaducado() && !Producto.ESTADO_DISPONIBLE.equals(producto.getEstado()))
            throw new ReglaNegocio("PRODUCTO_RETIRADO", "Reactiva la publicación retirada para volver a ofrecerla");
        producto.renovar();
        return respuestaPropia(producto);
    }
    @Transactional
    public ProductoResponse cambiarEstado(Long productoId, Usuario vendedor, String nuevoEstadoRaw) {
        Producto producto = exigirPropietario(bloquearProducto(productoId), vendedor);
        if (nuevoEstadoRaw == null || nuevoEstadoRaw.trim().isEmpty()) {
            throw new IllegalArgumentException("El estado es obligatorio");
        }
        String nuevoEstado = nuevoEstadoRaw.trim().toUpperCase();
        if (!ESTADOS_VALIDOS.contains(nuevoEstado)) {
            throw new IllegalArgumentException("Estado inválido. Valores permitidos: DISPONIBLE, INACTIVO, VENDIDO");
        }
        if (producto.isModerado()) {
            throw new Conflicto("PRODUCTO_MODERADO", "Esta publicación fue desactivada por un administrador.");
        }
        if (Producto.ESTADO_VENDIDO.equals(nuevoEstado)) {
            throw new ReglaNegocio("TRANSICION_INVALIDA", "Registra la venta para marcar el producto como vendido");
        }
        if (Producto.ESTADO_VENDIDO.equals(producto.getEstado())) {
            throw new ReglaNegocio("PRODUCTO_YA_VENDIDO", "Un producto vendido no puede cambiar de estado");
        }
        if (Producto.ESTADO_DISPONIBLE.equals(nuevoEstado)) {
            validarCantidad(producto.getCantidad());
            producto.renovar();
        } else {
            producto.setEstado(nuevoEstado);
        }
        return respuestaPropia(producto);
    }

    private Producto bloquearProducto(Long id) {
        return productos.buscarParaActualizar(id)
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));
    }

    @Transactional
    public ProductoResponse moderar(Long id, String estado, String motivo, Long adminId) {
        boolean desactivar = Producto.ESTADO_INACTIVO.equals(estado);
        if (!desactivar && !Producto.ESTADO_DISPONIBLE.equals(estado)) {
            throw new ReglaNegocio("ESTADO_INVALIDO", "Usa INACTIVO o DISPONIBLE");
        }
        if (motivo != null && motivo.length() > 300) {
            throw new ReglaNegocio("MOTIVO_INVALIDO", "El motivo admite hasta 300 caracteres");
        }
        Producto producto = bloquearProducto(id);
        if (Producto.ESTADO_VENDIDO.equals(producto.getEstado())) {
            throw new Conflicto("PRODUCTO_YA_VENDIDO", "El producto ya fue vendido");
        }
        if (!desactivar && !producto.isModerado()) {
            throw new Conflicto("PRODUCTO_NO_MODERADO", "La publicación no fue desactivada por moderación");
        }
        if (!desactivar) validarCantidad(producto.getCantidad());
        producto.moderar(desactivar, motivo);
        if (desactivar) reportes.atenderPorModeracion(id, adminId, Instant.now());
        return enriquecerLista(List.of(producto)).get(0);
    }

    @Transactional(readOnly = true)
    public CatalogoPaginadoResponse listarParaModeracion(String busqueda, String estado, int pagina, int tamano) {
        validarPagina(pagina, tamano);
        if (estado != null && !ESTADOS_VALIDOS.contains(estado)) {
            throw new ReglaNegocio("ESTADO_INVALIDO", "Estado de producto inválido");
        }
        String termino = busqueda == null ? "" : busqueda.trim().toLowerCase(Locale.ROOT);
        if ((long) pagina * tamano > Integer.MAX_VALUE) {
            throw new ReglaNegocio("PAGINACION_INVALIDA", "Desplazamiento de página demasiado grande");
        }
        var resultado = productos.buscarParaModeracion(estado == null ? "" : estado, termino,
                PageRequest.of(pagina, tamano));
        return new CatalogoPaginadoResponse(enriquecerLista(resultado.getContent()), pagina, tamano,
                resultado.getTotalElements(), resultado.getTotalPages(), resultado.isLast());
    }

    @Transactional
    public ProductoResponse aplicarDescuento(Long productoId, Usuario vendedor, Integer porcentaje) {
        Producto producto = exigirDuenoOcultandoAjenos(productoId, vendedor);
        if (Producto.ESTADO_VENDIDO.equals(producto.getEstado())) {
            throw new Conflicto("PRODUCTO_YA_VENDIDO", "No se puede modificar el descuento de un producto vendido");
        }
        if (porcentaje == null || porcentaje < 1 || porcentaje > 99) {
            throw new ReglaNegocio("PORCENTAJE_INVALIDO", "El porcentaje de descuento debe ser un entero entre 1 y 99");
        }
        Descuento descuento = descuentos.findById(productoId)
                .map(existente -> { existente.setPorcentaje(porcentaje.shortValue()); return existente; })
                .orElseGet(() -> new Descuento(productoId, porcentaje.shortValue()));
        descuentos.save(descuento);
        producto.registrarMovimiento();
        return respuestaPropia(producto);
    }

    @Transactional
    public void eliminarDescuento(Long productoId, Usuario vendedor) {
        Producto producto = exigirDuenoOcultandoAjenos(productoId, vendedor);
        if (Producto.ESTADO_VENDIDO.equals(producto.getEstado())) {
            throw new Conflicto("PRODUCTO_YA_VENDIDO", "No se puede retirar el descuento de un producto vendido");
        }
        Descuento descuento = descuentos.findById(productoId)
                .orElseThrow(() -> new RecursoNoEncontrado("DESCUENTO_NO_ENCONTRADO", "El producto no tiene un descuento activo"));
        descuentos.delete(descuento);
        producto.registrarMovimiento();
    }

    public static BigDecimal calcularPrecioFinal(BigDecimal precioBase, Integer porcentajeDescuento) {
        if (precioBase == null) return BigDecimal.ZERO;
        if (porcentajeDescuento == null || porcentajeDescuento <= 0) {
            return precioBase.setScale(2, RoundingMode.HALF_UP);
        }
        return precioBase.multiply(CIEN.subtract(BigDecimal.valueOf(porcentajeDescuento)))
                .divide(CIEN, 2, RoundingMode.HALF_UP);
    }

    @Transactional
    public ImagenDto agregarImagen(Long productoId, Usuario vendedor, MultipartFile archivo) {
        Producto producto = productos.buscarParaActualizar(productoId)
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));
        exigirPropietario(producto, vendedor);
        validarLimite(imagenes.findByProductoIdOrderByIdAsc(productoId).size() + 1);
        return guardarImagen(productoId, archivo);
    }

    private void validarLimite(int total) {
        if (total > MAX_IMAGENES_POR_PRODUCTO) {
            throw new ReglaNegocio("LIMITE_IMAGENES", "Un producto no puede tener más de " + MAX_IMAGENES_POR_PRODUCTO + " imágenes");
        }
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
            throw new ReglaNegocio("ULTIMA_IMAGEN", "El producto debe conservar al menos una imagen");
        }
        imagenes.delete(imagen);
        storage.eliminarSiExiste(imagen.getNombreArchivo());
    }

    @Transactional(readOnly = true)
    public CatalogoPaginadoResponse listarDisponiblesPaginado(Long categoriaId, String busqueda,
                                                              BigDecimal precioMin, BigDecimal precioMax,
                                                              int pagina, int tamano) {
        validarPagina(pagina, tamano);
        if (precioMin != null && precioMin.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReglaNegocio("RANGO_PRECIO_INVALIDO", "El precio mínimo no puede ser negativo");
        }
        if (precioMax != null && precioMax.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReglaNegocio("RANGO_PRECIO_INVALIDO", "El precio máximo no puede ser negativo");
        }
        if (precioMin != null && precioMax != null && precioMin.compareTo(precioMax) > 0) {
            throw new ReglaNegocio("RANGO_PRECIO_INVALIDO", "El precio mínimo no puede superar el precio máximo");
        }

        caducidad.alListar();
        Set<Long> activasIds = categorias.findByActivaTrueOrderByNombreAsc().stream()
                .map(Categoria::getId).collect(Collectors.toSet());
        if (categoriaId != null && !activasIds.contains(categoriaId)) {
            return new CatalogoPaginadoResponse(List.of(), pagina, tamano, 0, 0, true);
        }

        String termino = (busqueda == null || busqueda.trim().isEmpty()) ? null : busqueda.trim().toLowerCase(Locale.ROOT);
        List<Producto> base = productos.findByEstadoOrderByFechaCreacionDescIdDesc(Producto.ESTADO_DISPONIBLE).stream()
                .filter(p -> activasIds.contains(p.getCategoriaId()))
                .filter(p -> categoriaId == null || p.getCategoriaId().equals(categoriaId))
                .filter(p -> termino == null
                        || p.getTitulo().toLowerCase(Locale.ROOT).contains(termino)
                        || p.getDescripcion().toLowerCase(Locale.ROOT).contains(termino))
                .toList();

        if (base.isEmpty()) return new CatalogoPaginadoResponse(List.of(), pagina, tamano, 0, 0, true);

        List<Long> baseIds = base.stream().map(Producto::getId).toList();
        Map<Long, Integer> descPorProd = descuentos.findByProductoIdIn(baseIds).stream()
                .collect(Collectors.toMap(Descuento::getProductoId, d -> d.getPorcentaje().intValue()));

        List<Producto> filtradosPrecio = base.stream()
                .filter(p -> {
                    BigDecimal pFinal = calcularPrecioFinal(p.getPrecio(), descPorProd.get(p.getId()));
                    return (precioMin == null || pFinal.compareTo(precioMin) >= 0)
                            && (precioMax == null || pFinal.compareTo(precioMax) <= 0);
                })
                .toList();

        long totalElementos = filtradosPrecio.size();
        int totalPaginas = (int) Math.ceil((double) totalElementos / tamano);
        int desde = (int) Math.min((long) pagina * tamano, totalElementos);
        List<Producto> sublista = (desde >= filtradosPrecio.size())
                ? List.of()
                : filtradosPrecio.subList(desde, (int) Math.min((long) desde + tamano, totalElementos));

        List<ProductoResponse> contenido = enriquecerLista(sublista, descPorProd, null);
        boolean ultima = totalPaginas == 0 || pagina >= totalPaginas - 1;
        return new CatalogoPaginadoResponse(contenido, pagina, tamano, totalElementos, totalPaginas, ultima);
    }

    private static void validarPagina(int pagina, int tamano) {
        if (pagina < 0) throw new ReglaNegocio("PAGINACION_INVALIDA", "El número de página no puede ser negativo");
        if (tamano < 1 || tamano > TAMANO_PAGINA_MAXIMO) {
            throw new ReglaNegocio("PAGINACION_INVALIDA", "El tamaño de página debe estar entre 1 y " + TAMANO_PAGINA_MAXIMO);
        }
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarMios(Usuario vendedor) {
        if (vendedor == null) throw new AccesoDenegado("No autenticado");
        caducidad.alListar();
        return enriquecerLista(productos.findByVendedorIdOrderByFechaCreacionDescIdDesc(vendedor.getId()), vendedor.getId());
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtenerPorId(Long id, Usuario usuarioActual) {
        Producto p = productos.findById(id).orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));
        boolean esDuenoOAdmin = usuarioActual != null
                && (p.getVendedorId().equals(usuarioActual.getId()) || "ADMIN".equals(usuarioActual.getRol()));
        if (Producto.ESTADO_INACTIVO.equals(p.getEstado()) && !esDuenoOAdmin) {
            throw new RecursoNoEncontrado("Producto no encontrado");
        }
        return enriquecerLista(List.of(p), usuarioActual == null ? null : usuarioActual.getId()).get(0);
    }

    /** Detalle completo S3-T12: contactos públicos (solo con sesión) y banderas esPropietario, yaMostreInteres y miVenta. */
    @Transactional(readOnly = true)
    public ProductoDetalleResponse obtenerDetallePorId(Long id, Usuario usuarioActual) {
        ProductoResponse base = obtenerPorId(id, usuarioActual);
        boolean esPropietario = usuarioActual != null && base.vendedorId().equals(usuarioActual.getId());
        boolean yaMostreInteres = usuarioActual != null && !esPropietario
                && intereses.existsByProductoIdAndCompradorId(id, usuarioActual.getId());

        List<ContactoPublicoDto> contactosPublicos = (usuarioActual != null)
                ? contactos.findByUsuarioIdAndEsPublicoTrueOrderByIdAsc(base.vendedorId()).stream()
                        .map(ContactoPublicoDto::desde).toList()
                : List.of();

        MiVentaDto miVenta = usuarioActual == null || esPropietario ? null :
                ventas.findByProductoIdAndCompradorId(id, usuarioActual.getId()).map(v -> {
                    Optional<Calificacion> cal = calificaciones.findByVentaId(v.getId());
                    return new MiVentaDto(v.getId(), v.getFecha(), v.getCantidad(), cal.isPresent(),
                            cal.map(c -> c.getEstrellas().intValue()).orElse(null),
                            cal.map(Calificacion::getComentario).orElse(null));
                }).orElse(null);

        return new ProductoDetalleResponse(
                base.id(), base.titulo(), base.descripcion(), base.cantidad(), base.condicion(), base.precio(), base.precioFinal(),
                base.descuentoPorcentaje(), base.estado(), base.moderado(), base.categoriaId(), base.categoriaNombre(),
                base.vendedorId(), base.vendedorNombre(), base.imagenPrincipal(), base.imagenes(),
                base.fechaCreacion(), usuarios.findById(base.vendedorId()).map(Usuario::getFotoPerfil)
                        .map(ImagenStorageService::urlImagen).orElse(null),
                contactosPublicos, esPropietario, yaMostreInteres, miVenta, base.vendedorReputacion(),
                base.caducado(), base.fechaCaducidad()
        );
    }

    public List<ProductoResponse> enriquecerLista(List<Producto> lista) {
        return enriquecerLista(lista, null);
    }

    private List<ProductoResponse> enriquecerLista(List<Producto> lista, Long usuarioId) {
        if (lista.isEmpty()) return List.of();
        List<Long> prodIds = lista.stream().map(Producto::getId).toList();
        Map<Long, Integer> descPorProd = descuentos.findByProductoIdIn(prodIds).stream()
                .collect(Collectors.toMap(Descuento::getProductoId, d -> d.getPorcentaje().intValue()));
        return enriquecerLista(lista, descPorProd, usuarioId);
    }

    private List<ProductoResponse> enriquecerLista(List<Producto> lista, Map<Long, Integer> descPorProd, Long usuarioId) {
        if (lista.isEmpty()) return List.of();
        Set<Long> catIds = lista.stream().map(Producto::getCategoriaId).collect(Collectors.toSet());
        Set<Long> vendIds = lista.stream().map(Producto::getVendedorId).collect(Collectors.toSet());
        List<Long> prodIds = lista.stream().map(Producto::getId).toList();
        var reputaciones = ventas.reputaciones(vendIds);
        Map<Long, String> nombresCat = categorias.findAllById(catIds).stream()
                .collect(Collectors.toMap(Categoria::getId, Categoria::getNombre));
        Map<Long, String> nombresVend = usuarios.findAllById(vendIds).stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
        Map<Long, List<ImagenDto>> imgsPorProd = imagenes.findByProductoIdInOrderByIdAsc(prodIds).stream()
                .collect(Collectors.groupingBy(ImagenProducto::getProductoId,
                        Collectors.mapping(ImagenDto::desde, Collectors.toList())));
        return lista.stream().map(p -> armarRespuesta(
                p, p.getVendedorId().equals(usuarioId), descPorProd.get(p.getId()),
                nombresCat.getOrDefault(p.getCategoriaId(), ""),
                nombresVend.getOrDefault(p.getVendedorId(), ""),
                reputaciones.getOrDefault(p.getVendedorId(), ReputacionDto.NUEVO),
                imgsPorProd.getOrDefault(p.getId(), List.of()))).toList();
    }

    private ProductoResponse armarRespuesta(Producto p, boolean propio, Integer porcentajeDesc, String catNombre, String vendNombre, ReputacionDto reputacion, List<ImagenDto> imgs) {
        String principal = imgs.isEmpty() ? null : imgs.get(0).url();
        BigDecimal precioFinal = calcularPrecioFinal(p.getPrecio(), porcentajeDesc);
        return new ProductoResponse(p.getId(), p.getTitulo(), p.getDescripcion(), p.getCantidad(), p.getCondicion(), p.getPrecio(), precioFinal,
                porcentajeDesc, p.getEstado(), p.isModerado(), p.getCategoriaId(), catNombre, p.getVendedorId(), vendNombre,
                principal, imgs, p.getFechaCreacion(), reputacion, p.isCaducado(),
                propio ? caducidad.vencimiento(p.getFechaRenovacion()) : null);
    }

    public static String validarTexto(String valor, String msgVacio, int maxLen, String msgLargo) {
        if (valor == null || valor.trim().isEmpty()) throw new IllegalArgumentException(msgVacio);
        String limpio = valor.trim();
        if (limpio.length() > maxLen) throw new IllegalArgumentException(msgLargo);
        return limpio;
    }

    private static int validarCantidad(Integer cantidad) {
        if (cantidad == null || cantidad < 1 || cantidad > 999) {
            throw new ReglaNegocio("CANTIDAD_INVALIDA", "La cantidad debe ser un entero entre 1 y 999");
        }
        return cantidad;
    }

    public static BigDecimal validarPrecio(BigDecimal precio) {
        if (precio == null) throw new IllegalArgumentException("El precio es obligatorio");
        if (precio.compareTo(BigDecimal.ZERO) <= 0) throw new ReglaNegocio("PRECIO_INVALIDO", "El precio debe ser mayor que cero");
        return precio.setScale(2, RoundingMode.HALF_UP);
    }
}