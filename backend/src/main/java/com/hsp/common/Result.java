package com.hsp.common;

import lombok.Data;

/**
 * 统一响应结果。
 * code：200 成功；400 参数错误；401 未登录；403 无权限；404 不存在；500 系统或业务错误。
 */
@Data
public class Result<T> {

    public static final int SUCCESS = 200;

    private int code;
    private String message;
    private T data;
    private long timestamp = System.currentTimeMillis();

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.setCode(SUCCESS);
        r.setMessage("success");
        r.setData(data);
        return r;
    }

    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.setCode(code);
        r.setMessage(message);
        return r;
    }

    public static <T> Result<T> fail(String message) {
        return fail(500, message);
    }
}
