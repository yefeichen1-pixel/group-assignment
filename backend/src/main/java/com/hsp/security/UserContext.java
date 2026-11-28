package com.hsp.security;

import com.hsp.common.BusinessException;

/**
 * 登录用户上下文（基于 ThreadLocal）
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    /** 获取当前登录用户，未登录抛出 401 */
    public static LoginUser get() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw BusinessException.unauthorized("请先登录");
        }
        return user;
    }

    public static LoginUser getOrNull() {
        return HOLDER.get();
    }

    public static Long getUserId() {
        return get().userId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
