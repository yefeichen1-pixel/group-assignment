package com.hsp.common.enums;

import com.hsp.common.BusinessException;

/**
 * 用户角色：学校 / 教师 / 学生 / 家长 四方
 */
public enum Role {

    ADMIN("学校管理员"),
    TEACHER("教师"),
    STUDENT("学生"),
    PARENT("家长");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 根据数据库中保存的角色编码解析，非法值抛出异常 */
    public static Role of(String code) {
        if (code != null) {
            for (Role r : values()) {
                if (r.name().equalsIgnoreCase(code)) {
                    return r;
                }
            }
        }
        throw new BusinessException("未知角色：" + code);
    }
}
