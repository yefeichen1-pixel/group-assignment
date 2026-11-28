package com.hsp.modules.leave.dto;

import com.hsp.common.dto.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/** 请假查询条件 */
@Data
@EqualsAndHashCode(callSuper = true)
public class LeaveQuery extends PageParam {

    /** PENDING_TEACHER/PENDING_SCHOOL/APPROVED/REJECTED/WITHDRAWN */
    private String status;
    /** SICK/PERSONAL/OTHER */
    private String leaveType;
    /** 学生姓名关键字（教师 / 管理员） */
    private String keyword;
    /** 请假开始时间落在该日期范围内 */
    private LocalDate startDate;
    private LocalDate endDate;
}
