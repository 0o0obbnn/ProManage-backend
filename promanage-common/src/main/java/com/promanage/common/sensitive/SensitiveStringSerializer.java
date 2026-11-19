package com.promanage.common.sensitive;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.ContextualSerializer;

import java.io.IOException;

/**
 * 敏感字符串序列化器
 */
public class SensitiveStringSerializer extends JsonSerializer<String> implements ContextualSerializer {

    private final SensitiveType sensitiveType;

    public SensitiveStringSerializer() {
        super();
        this.sensitiveType = null;
    }

    private SensitiveStringSerializer(final SensitiveType sensitiveType) {
        super();
        this.sensitiveType = sensitiveType;
    }

    @Override
    public void serialize(final String value, final JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (sensitiveType == null) {
            gen.writeString(value);
            return;
        }
        gen.writeString(SensitiveMaskingUtils.mask(value, sensitiveType));
    }

    @Override
    public JsonSerializer<?> createContextual(final SerializerProvider prov, final BeanProperty property) throws JsonMappingException {
        if (property == null) {
            return prov.findNullValueSerializer(property);
        }
        Sensitive sensitive = property.getAnnotation(Sensitive.class);
        if (sensitive == null) {
            sensitive = property.getContextAnnotation(Sensitive.class);
        }
        if (sensitive == null) {
            return prov.findValueSerializer(property.getType(), property);
        }
        return new SensitiveStringSerializer(sensitive.type());
    }
}
