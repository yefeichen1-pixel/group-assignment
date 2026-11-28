package com.hsp.system.vo;

import com.hsp.common.enums.Role;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户信息（不含密码） */
@Data
public class UserVO {

    private Long id;
    private String username;
    private String realName;
    private Role role;
    private Integer gender;
    private String phone;
    private String email;
    private String avatar;
    private String studentNo;
    private Long classId;
    private String className;
    /** 家长关联的学生ID */
    private Long studentId;
    /** 家长关联的学生姓名 */
    private String studentName;
    private Integer status;
    private String remark;
    private LocalDateTime lastLoginTime;
    private LocalDateTime createdTime;
}
