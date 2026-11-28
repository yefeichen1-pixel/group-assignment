package com.hsp.security;

import com.hsp.common.enums.Role;

/**
 * 当前登录用户信息（拦截器解析 token 后放入线程上下文）
 *
 * @param userId    用户ID
 * @param username  登录账号
 * @param realName  姓名
 * @param role      角色
 * @param classId   班级ID（学生为本人班级，家长为孩子班级，教师和管理员为 null）
 * @param studentId 学生ID（学生为本人，家长为孩子，教师和管理员为 null）
 */
public record LoginUser(Long userId, String username, String realName, Role role, Long classId, Long studentId) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isTeacher() {
        return role == Role.TEACHER;
    }

    public boolean isStudent() {
        return role == Role.STUDENT;
    }

    public boolean isParent() {
        return role == Role.PARENT;
    }

    /** 学生或家长 */
    public boolean isFamily() {
        return isStudent() || isParent();
    }
}
