package com.hsp.modules.leave.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** 审批意见请求 */
@Data
public class LeaveActionRequest {

    @Size(max = 500, message = "审批意见不能超过 500 个字符")
    private String comment;
}
