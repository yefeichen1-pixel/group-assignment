package com.hsp.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Jackson 配置：统一日期时间的序列化与反序列化格式。
 * 输出：yyyy-MM-dd HH:mm:ss / yyyy-MM-dd
 * 输入：兼容 yyyy-MM-dd HH:mm:ss、yyyy-MM-dd HH:mm、yyyy-MM-dd、ISO 格式（yyyy-MM-ddTHH:mm:ss）
 */
@Configuration
public class JacksonConfig {

    public static final DateTimeFormatter DATETIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final DateTimeFormatter[] DATETIME_INPUTS = {
            DATETIME_FORMAT,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ISO_LOCAL_DATE_TIME
    };

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        JsonDeserializer<LocalDateTime> datetimeDeserializer = new JsonDeserializer<>() {
            @Override
            public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                String text = p.getText();
                if (text == null || text.isBlank()) {
                    return null;
                }
                text = text.trim();
                if (text.length() == 10) {
                    return LocalDate.parse(text, DATE_FORMAT).atStartOfDay();
                }
                for (DateTimeFormatter f : DATETIME_INPUTS) {
                    try {
                        return LocalDateTime.parse(text, f);
                    } catch (DateTimeParseException ignored) {
                        // 尝试下一种格式
                    }
                }
                throw new IOException("日期时间格式不正确：" + text);
            }
        };
        JsonDeserializer<LocalDate> dateDeserializer = new JsonDeserializer<>() {
            @Override
            public LocalDate deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                String text = p.getText();
                if (text == null || text.isBlank()) {
                    return null;
                }
                try {
                    return LocalDate.parse(text.trim(), DATE_FORMAT);
                } catch (DateTimeParseException e) {
                    throw new IOException("日期格式不正确：" + text);
                }
            }
        };
        return builder -> builder
                .serializerByType(LocalDateTime.class,
                        new com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer(DATETIME_FORMAT))
                .deserializerByType(LocalDateTime.class, datetimeDeserializer)
                .serializerByType(LocalDate.class,
                        new com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer(DATE_FORMAT))
                .deserializerByType(LocalDate.class, dateDeserializer);
    }
}
