package com.hsp.security;

import com.hsp.common.BusinessException;
import com.hsp.common.enums.Role;
import com.hsp.config.AppProperties;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** JWT 工具测试：签发与解析、令牌版本、篡改与伪造 */
class JwtUtilTest {

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("unit-test-secret-key-for-jwt-at-least-32-chars");
        props.getJwt().setExpireHours(1);
        jwtUtil = new JwtUtil(props);
    }

    @Test
    void generatedTokenShouldRoundTrip() {
        String token = jwtUtil.generate(100L, Role.PARENT, 3);
        Claims claims = jwtUtil.parse(token);
        assertEquals("100", claims.getSubject());
        assertEquals("PARENT", claims.get("role"));
        assertEquals(3, JwtUtil.versionOf(claims));
    }

    @Test
    void nullVersionShouldBeTreatedAsZero() {
        Claims claims = jwtUtil.parse(jwtUtil.generate(1L, Role.STUDENT, null));
        assertEquals(0, JwtUtil.versionOf(claims));
    }

    @Test
    void tokensOfDifferentVersionsShouldDiffer() {
        String v1 = jwtUtil.generate(1L, Role.TEACHER, 1);
        String v2 = jwtUtil.generate(1L, Role.TEACHER, 2);
        assertNotEquals(v1, v2);
    }

    @Test
    void tamperedTokenShouldBeRejected() {
        String token = jwtUtil.generate(1L, Role.ADMIN, 0);
        String tampered = token.substring(0, token.length() - 3) + "abc";
        BusinessException ex = assertThrows(BusinessException.class, () -> jwtUtil.parse(tampered));
        assertEquals(401, ex.getCode());
    }

    @Test
    void garbageTokenShouldBeRejected() {
        assertThrows(BusinessException.class, () -> jwtUtil.parse("not-a-jwt"));
    }

    @Test
    void tokenSignedWithOtherSecretShouldBeRejected() {
        AppProperties other = new AppProperties();
        other.getJwt().setSecret("another-secret-key-which-is-long-enough-32");
        String token = new JwtUtil(other).generate(1L, Role.TEACHER, 0);
        assertThrows(BusinessException.class, () -> jwtUtil.parse(token));
    }
}
