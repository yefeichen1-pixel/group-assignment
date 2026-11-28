package com.hsp.modules.leave.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 请假申请
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("leave_request")
public class LeaveRequest extends BaseEntity {

    /** 请假单号，如 QJ202611280001 */
    private String leaveNo;
    private Long studentId;
    /** 申请人（学生本人或家长） */
    private Long applicantId;
    /** STUDENT / PARENT */
    private String applicantRole;
    /** SICK病假/PERSONAL事假/OTHER其他 */
    private String leaveType;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /** 请假时长（小时） */
    private BigDecimal durationHours;
    private String reason;
    /** 证明材料 JSON 数组字符串 */
    private String attachments;
    /**
     * PENDING_TEACHER待班主任审批 / PENDING_SCHOOL待学校审批 / APPROVED已通过 /
     * REJECTED已驳回 / WITHDRAWN已撤回
     */
    private String status;
    /** 家长知晓确认时间（学生本人发起时） */
    private LocalDateTime parentAckTime;
    /** 审批完成时间 */
    private LocalDateTime finishedTime;
}
