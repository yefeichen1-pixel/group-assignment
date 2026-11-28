package com.hsp.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 用户表（学校管理员 / 教师 / 学生 / 家长）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user")
public class User extends BaseEntity {

    private String username;
    private String password;
    private String realName;
    /** ADMIN / TEACHER / STUDENT / PARENT */
    private String role;
    /** 0未知 1男 2女 */
    private Integer gender;
    private String phone;
    private String email;
    private String avatar;
    /** 学号（学生） */
    private String studentNo;
    /** 所属班级ID（学生） */
    private Long classId;
    /** 关联的孩子ID（家长） */
    private Long studentId;
    /** 1正常 0停用 */
    private Integer status;
    /** 令牌版本：修改/重置密码时加 1，使旧令牌失效 */
    private Integer tokenVersion;
    private String remark;
    private LocalDateTime lastLoginTime;
}
