package com.hsp.modules.leave.dto;

import com.hsp.common.model.Attachment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 请假申请请求 */
@Data
public class LeaveApplyRequest {

    /** SICK病假/PERSONAL事假/OTHER其他 */
    @NotBlank(message = "请选择请假类型")
    private String leaveType;

    @NotNull(message = "请选择开始时间")
    private LocalDateTime startTime;

    @NotNull(message = "请选择结束时间")
    private LocalDateTime endTime;

    @NotBlank(message = "请填写请假事由")
    @Size(max = 500, message = "请假事由不能超过 500 个字符")
    private String reason;

    /** 证明材料（病历、诊断证明等） */
    private List<Attachment> attachments;
}
