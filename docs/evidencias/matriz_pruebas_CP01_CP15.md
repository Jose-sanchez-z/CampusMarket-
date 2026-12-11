# Matriz de pruebas CP-01 a CP-15 · parte backend/API (S4-T10, E07)

**Estado:** BORRADOR. Las referencias salen de los tests que existen en `Developers`; la columna **Resultado** se completa al ejecutar cada comando.
**Filas con ⏳ E08:** esperan la confirmación de E08 (sábado 12 dic) de qué test automatizado cubre el caso.

Comando base (desde `backend/`): `.\mvnw.cmd test "-Dtest=Clase#metodo1+metodo2"`

| Caso | HU | Flujo a demostrar | Test automatizado (referencia) | Comando | Resultado |
|------|----|-------------------|--------------------------------|---------|-----------|
| CP-01 | HU-01 | Registro válido (202, PENDIENTE) y correo duplicado rechazado | `AuthRegistroContratoTest#registroNuevoDa202`, `#registroDuplicadoDa409` | `-Dtest="AuthRegistroContratoTest"` | ☐ |
| CP-02 | HU-02 | Activación con token válido; rechazo de token vencido/usado | `AuthVerificacionContratoTest#tokenCorrectoActivaCuentaYQuedaUsado`, `#tokenVencidoNoActiva`, `#tokenUsadoNoActiva`; negativas: `SeguridadTokensNegativoTest` | `-Dtest="AuthVerificacionContratoTest,SeguridadTokensNegativoTest"` | ☐ |
| CP-03 | HU-03 | Login con cookie HttpOnly, rechazo de PENDIENTE y logout | `AuthSesionTest#loginActivaCreaCookieHttpOnly`, `#cuentaPendienteEsDenegada`, `#logoutRevocaLaSesion`; negativas: `SeguridadSesionNegativoTest` | `-Dtest="AuthSesionTest,SeguridadSesionNegativoTest"` | ☐ |
| CP-04 | HU-04 | Solicitud genérica de recuperación, cambio de clave y revocación de sesiones | `AuthRecuperacionContratoTest#solicitarCorreoExistenteEnviaTokenYRespondeGenerico`, `#solicitarCorreoInexistenteDaLaMismaRespuestaYNoEnvia`, `#tokenValidoCambiaClaveMarcaUsadoYRevocaSesiones` | `-Dtest="AuthRecuperacionContratoTest"` | ☐ |
| CP-05 | HU-05 | Edición de perfil y ocultamiento de contacto privado | `PerfilContactosContratoTest#patchCambiaElNombreYSePersiste`, `#otroUsuarioNoVeElContactoPrivado`, `#alVolverPrivadoUnContactoDejaDeSerPublico` | `-Dtest="PerfilContactosContratoTest"` | ☐ |
| CP-06 | HU-06 | Creación de categoría por ADMIN y 403 para estudiante | 403: `SeguridadAutorizacionNegativoTest#estudianteNoPuedeUsarLasRutasDeAdminCategorias`, `#controlPositivo_adminSiAccedeAlCatalogoAdmin`. Creación por ADMIN: ⏳ E08 | `-Dtest="SeguridadAutorizacionNegativoTest"` | ☐ |
| CP-07 | HU-07 | Publicación con foto válida y 422 por imagen excedida | ⏳ E08. Candidatos: `EdicionImagenesProductoTest#subeImagenValidaYRechazaArchivoFalso`, `#respetaLimiteDe5ImagenesYPermiteEliminar`, `CategoriaProductoTest` | `-Dtest="EdicionImagenesProductoTest,CategoriaProductoTest"` | ☐ |
| CP-08 | HU-08 | Edición de precio por dueño y rechazo 403/404 a ajeno | `EdicionImagenesProductoTest#duenoEditaProductoYRechazaTercerosCon403`; negativas: `SeguridadAutorizacionNegativoTest#bNoPuedeEditarElProductoDeA` | `-Dtest="EdicionImagenesProductoTest#duenoEditaProductoYRechazaTercerosCon403,SeguridadAutorizacionNegativoTest#bNoPuedeEditarElProductoDeA"` | ☐ |
| CP-09 | HU-09 | Filtros combinados (DISPONIBLE) y paginación sin duplicados | ⏳ E08. Candidato: `DescuentoCatalogoTest#filtraPorTextoCategoriaRangoPrecioFinalYPagina` | `-Dtest="DescuentoCatalogoTest#filtraPorTextoCategoriaRangoPrecioFinalYPagina"` | ☐ |
| CP-10 | HU-10 | Detalle con precio final, WhatsApp público y sin contacto privado | `DetalleCalificacionTest#detalleOcultaContactosSinSesionYExponeSoloPublicosConSesion`; negativa: `SeguridadAutorizacionNegativoTest#contactoPrivadoNuncaApareceEnElDetalleDelProducto` | `-Dtest="DetalleCalificacionTest#detalleOcultaContactosSinSesionYExponeSoloPublicosConSesion,SeguridadAutorizacionNegativoTest#contactoPrivadoNuncaApareceEnElDetalleDelProducto"` | ☐ |
| CP-11 | HU-11 | Descuento 20 % sin alterar el precio base y 422 con 110 % | ⏳ E08. Candidato: `DescuentoCatalogoTest#aplicaYRetiraDescuentoSinAlterarPrecioBase` (confirmar el caso 110 %) | `-Dtest="DescuentoCatalogoTest"` | ☐ |
| CP-12 | HU-12 | Interés único por comprador y rechazo al propio vendedor | `InteresContratoTest#interesValidoDa201ConIdProductoYFecha`, `#interesRepetidoDa409InteresDuplicadoYSeGuardaUnaSolaVez`, `#elVendedorNoPuedeInteresarseEnSuProducto` | `-Dtest="InteresContratoTest"` | ☐ |
| CP-13 | HU-13 | Venta atómica (VENDIDO) y rechazo a segunda venta (409) | `VentaContratoTest#ventaValidaCreaUnaFilaYMarcaElProductoVendido`, `#segundaVentaDelMismoProductoDa409YSigueHabiendoUnaSolaFila`, `#dosSolicitudesSimultaneasTerminanConUnaSolaVenta` (concurrencia) | `-Dtest="VentaContratoTest"` | ☐ |
| CP-14 | HU-14 | Calificación única (1–5) por comprador y 403 a no participante | `DetalleCalificacionTest#calificacionUnicaPorCompradorYValidaciones`; negativa: `SeguridadAutorizacionNegativoTest#bNoPuedeCalificarLaVentaDeOtros` | `-Dtest="DetalleCalificacionTest#calificacionUnicaPorCompradorYValidaciones,SeguridadAutorizacionNegativoTest#bNoPuedeCalificarLaVentaDeOtros"` | ☐ |
| CP-15 | HU-15 | Desactivación por ADMIN (sale del catálogo) y 403 a estudiante | `ModeracionProductoTest#adminDesactivaPublicacionAjenaYDesapareceDelCatalogoYLaBusqueda`, `#moderacionExigeSesionAdminInclusoSiElEstudianteEsPropietario` | `-Dtest="ModeracionProductoTest"` | ☐ |

## Cómo completar el domingo 13 dic

1. Pedir a E08 (sábado) las referencias de CP-06, CP-07, CP-09 y CP-11 y reemplazar los ⏳.
2. Ejecutar cada comando de la tabla; anotar `PASS` o `FAIL` y la fecha en la columna **Resultado**.
3. Ejecutar la suite completa y pegar la línea `Tests run: X, Failures: 0, Errors: 0`.
4. Si un caso falla, no lo marques PASS: abre un hallazgo en `docs/qa/auditoria_seguridad_s4.md`.
