package com.hsp.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 统一返回结果测试 */
class ResultTest {

    @Test
    void okShouldCarryDataAndSuccessCode() {
        Result<String> result = Result.ok("data");
        assertEquals(Result.SUCCESS, result.getCode());
        assertEquals("success", result.getMessage());
        assertEquals("data", result.getData());
    }

    @Test
    void okWithoutDataShouldKeepDataNull() {
        Result<Void> result = Result.ok();
        assertEquals(Result.SUCCESS, result.getCode());
        assertEquals(null, result.getData());
    }

    @Test
    void failShouldCarryCodeAndMessage() {
        Result<Void> result = Result.fail(403, "无权限");
        assertEquals(403, result.getCode());
        assertEquals("无权限", result.getMessage());
    }
}
