package com.hsp.modules.leave.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 审批记录（流程节点） */
@Data
public class ApprovalVO {

    private Long id;
    /** 环节：0提交 1班主任审批 2学校审批 */
    private Integer step;
    private Long approverId;
    private String approverName;
    private String approverRole;
    /** SUBMIT/APPROVE/REJECT/WITHDRAW */
    private String action;
    private String comment;
    private LocalDateTime approveTime;
}
