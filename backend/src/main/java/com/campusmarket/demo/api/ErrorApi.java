package com.campusmarket.demo.api;

import java.util.Map;

public record ErrorApi(String codigo, String mensaje, Map<String, String> campos) {
    public ErrorApi(String codigo, String mensaje) {
        this(codigo, mensaje, Map.of());
    }
}
