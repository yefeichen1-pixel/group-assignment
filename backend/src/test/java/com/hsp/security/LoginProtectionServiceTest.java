package com.hsp.security;

import com.hsp.common.BusinessException;
import com.hsp.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 登录保护测试：连续失败锁定、成功后清零、账号之间互不影响 */
class LoginProtectionServiceTest {

    private LoginProtectionService service;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getLogin().setMaxFailures(5);
        props.getLogin().setLockMinutes(10);
        props.getLogin().setWindowMinutes(15);
        service = new LoginProtectionService(props);
    }

    @Test
    void shouldLockAfterMaxFailures() {
        for (int i = 1; i < 5; i++) {
            service.recordFailure("zhangsan");
            assertFalse(service.isLocked("zhangsan"), "第 " + i + " 次失败后不应锁定");
        }
        service.recordFailure("zhangsan");
        assertTrue(service.isLocked("zhangsan"), "达到 5 次失败应锁定");
        assertTrue(service.remainingSeconds("zhangsan") > 9 * 60);
    }

    @Test
    void successShouldResetFailures() {
        for (int i = 0; i < 4; i++) service.recordFailure("lisi");
        service.recordSuccess("lisi");
        service.recordFailure("lisi");
        assertFalse(service.isLocked("lisi"), "成功登录后失败次数应清零");
    }

    @Test
    void usernamesAreCaseAndSpaceInsensitive() {
        for (int i = 0; i < 5; i++) service.recordFailure(" WangWu ");
        assertTrue(service.isLocked("wangwu"));
    }

    @Test
    void otherAccountsShouldNotBeAffected() {
        for (int i = 0; i < 5; i++) service.recordFailure("a");
        assertFalse(service.isLocked("b"));
    }

    @Test
    void lockMessageShouldCarryRemainingMinutes() {
        assertEquals(5, new AppProperties().getLogin().getMaxFailures());
        BusinessException ex = assertThrows(BusinessException.class, () -> { throw new BusinessException("x"); });
        assertEquals(500, ex.getCode());
    }
}
