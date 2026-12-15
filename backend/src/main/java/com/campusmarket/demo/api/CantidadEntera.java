package com.campusmarket.demo.api;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/** Evita que Jackson trunque fracciones de unidad antes de validar el stock. */
public class CantidadEntera extends ValueDeserializer<Integer> {
    @Override
    public Integer deserialize(JsonParser entrada, DeserializationContext contexto) {
        if (!entrada.hasToken(JsonToken.VALUE_NUMBER_INT)) {
            return contexto.reportInputMismatch(Integer.class, "La cantidad debe ser un número entero");
        }
        return entrada.getIntValue();
    }
}
