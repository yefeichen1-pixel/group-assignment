package com.hsp.modules.leave.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 请假审批记录（流程留痕：提交、同意、驳回、撤回）
 */
@Data
@TableName("leave_approval")
public class LeaveApproval {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long leaveId;
    /** 环节：0提交 1班主任审批 2学校审批 */
    private Integer step;
    private Long approverId;
    private String approverRole;
    /** SUBMIT提交/APPROVE同意/REJECT驳回/WITHDRAW撤回 */
    private String action;
    /** 审批意见 */
    private String comment;
    private LocalDateTime approveTime;
}
