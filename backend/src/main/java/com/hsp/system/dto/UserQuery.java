package com.hsp.system.dto;

import com.hsp.common.dto.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 用户分页查询条件 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserQuery extends PageParam {

    /** 角色：ADMIN/TEACHER/STUDENT/PARENT */
    private String role;
    /** 关键字：账号 / 姓名 / 学号 / 手机号 / 家长对应的孩子姓名 */
    private String keyword;
    private Long classId;
    private Integer status;
}
