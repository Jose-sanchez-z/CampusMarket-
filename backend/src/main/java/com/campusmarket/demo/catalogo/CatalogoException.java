package com.campusmarket.demo.catalogo;

import org.springframework.http.HttpStatus;

/** Excepciones de dominio para catálogo, productos, descuentos e imágenes. */
public abstract class CatalogoException extends RuntimeException {
    private final HttpStatus status;
    private final String codigo;

    protected CatalogoException(HttpStatus status, String codigo, String mensaje) {
        super(mensaje);
        this.status = status;
        this.codigo = codigo;
    }

    public HttpStatus getStatus() { return status; }
    public String getCodigo() { return codigo; }

    public static class RecursoNoEncontrado extends CatalogoException {
        public RecursoNoEncontrado(String mensaje) {
            super(HttpStatus.NOT_FOUND, "RECURSO_NO_ENCONTRADO", mensaje);
        }
        public RecursoNoEncontrado(String codigo, String mensaje) {
            super(HttpStatus.NOT_FOUND, codigo, mensaje);
        }
    }

    public static class AccesoDenegado extends CatalogoException {
        public AccesoDenegado(String mensaje) {
            super(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", mensaje);
        }
    }

    public static class Conflicto extends CatalogoException {
        public Conflicto(String mensaje) {
            super(HttpStatus.CONFLICT, "CONFLICTO", mensaje);
        }
        public Conflicto(String codigo, String mensaje) {
            super(HttpStatus.CONFLICT, codigo, mensaje);
        }
    }

    public static class ReglaNegocio extends CatalogoException {
        public ReglaNegocio(String mensaje) {
            super(HttpStatus.UNPROCESSABLE_CONTENT, "REGLA_NEGOCIO", mensaje);
        }
        public ReglaNegocio(String codigo, String mensaje) {
            super(HttpStatus.UNPROCESSABLE_CONTENT, codigo, mensaje);
        }
    }
}