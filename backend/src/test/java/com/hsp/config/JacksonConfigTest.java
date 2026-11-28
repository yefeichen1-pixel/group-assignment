package com.hsp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 日期时间序列化测试：验证接口统一使用 yyyy-MM-dd HH:mm:ss 输出，
 * 并兼容多种常见输入格式（空格分隔、无秒、ISO、仅日期）。
 */
class JacksonConfigTest {

    /** 使用与生产一致的自定义配置构建 ObjectMapper */
    private static final ObjectMapper MAPPER = buildMapper();

    private static ObjectMapper buildMapper() {
        Jackson2ObjectMapperBuilder builder = Jackson2ObjectMapperBuilder.json();
        new JacksonConfig().jacksonCustomizer().customize(builder);
        return builder.build();
    }

    private LocalDateTime parse(String json) throws Exception {
        return MAPPER.readValue(json, LocalDateTime.class);
    }

    @Test
    void shouldSerializeWithSpacePattern() throws Exception {
        String json = MAPPER.writeValueAsString(LocalDateTime.of(2026, 11, 28, 8, 5, 9));
        assertEquals("\"2026-11-28 08:05:09\"", json);
    }

    @Test
    void shouldSerializeDateOnly() throws Exception {
        String json = MAPPER.writeValueAsString(LocalDate.of(2026, 11, 28));
        assertEquals("\"2026-11-28\"", json);
    }

    @Test
    void shouldAcceptDateTimeWithSpace() throws Exception {
        assertEquals(LocalDateTime.of(2026, 11, 28, 8, 0, 0), parse("\"2026-11-28 08:00:00\""));
    }

    @Test
    void shouldAcceptDateTimeWithoutSeconds() throws Exception {
        assertEquals(LocalDateTime.of(2026, 11, 28, 8, 0), parse("\"2026-11-28 08:00\""));
    }

    @Test
    void shouldAcceptIsoDateTime() throws Exception {
        assertEquals(LocalDateTime.of(2026, 11, 28, 8, 0, 0), parse("\"2026-11-28T08:00:00\""));
    }

    @Test
    void shouldAcceptDateOnly() throws Exception {
        assertEquals(LocalDateTime.of(2026, 11, 28, 0, 0), parse("\"2026-11-28\""));
    }

    @Test
    void shouldReturnNullForBlank() throws Exception {
        assertNull(parse("\"   \""));
    }

    @Test
    void shouldRejectGarbage() {
        assertThrows(Exception.class, () -> parse("\"昨天早上\""));
    }
}
