package com.hsp.modules.leave.vo;

import com.hsp.common.model.Attachment;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 请假申请信息 */
@Data
public class LeaveVO {

    private Long id;
    private String leaveNo;
    private Long studentId;
    private String studentNo;
    private String studentName;
    private Long classId;
    private String className;
    private Long applicantId;
    private String applicantName;
    /** STUDENT / PARENT */
    private String applicantRole;
    /** SICK/PERSONAL/OTHER */
    private String leaveType;
    private String leaveTypeText;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private BigDecimal durationHours;
    /** 时长文字描述，如：1天10小时 */
    private String durationText;
    private String reason;
    private List<Attachment> attachments;
    private String status;
    private String statusText;
    /** 是否需要家长确认知晓（学生本人发起且家长尚未确认） */
    private Boolean needParentAck;
    private LocalDateTime parentAckTime;
    private LocalDateTime finishedTime;
    private LocalDateTime createdTime;
    /** 审批流程记录（详情返回） */
    private List<ApprovalVO> approvals;
}
