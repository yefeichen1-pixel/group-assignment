package com.hsp.system.dto;

import com.hsp.common.enums.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新增 / 修改用户请求 */
@Data
public class UserSaveRequest {

    /** 修改时传入 */
    private Long id;

    /** 登录账号（创建后不可修改）：字母开头，字母/数字/下划线，3-20 位 */
    @NotBlank(message = "请输入登录账号")
    @Size(min = 3, max = 20, message = "账号长度需为 3-20 位")
    private String username;

    @NotBlank(message = "请输入姓名")
    @Size(max = 50, message = "姓名不能超过 50 个字符")
    private String realName;

    /** 角色（创建后不可修改） */
    @NotNull(message = "请选择角色")
    private Role role;

    /** 0未知 1男 2女 */
    private Integer gender;

    private String phone;
    private String email;
    /** 学号（学生必填） */
    private String studentNo;
    /** 所属班级（学生必填） */
    private Long classId;
    /** 关联的学生（家长必填） */
    private Long studentId;
    private String remark;
    /** 1正常 0停用 */
    private Integer status;
}
