package com.hsp.system.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/** 新增 / 修改科目请求 */
@Data
public class SubjectSaveRequest {

    private Long id;

    @NotBlank(message = "请输入科目名称")
    private String subjectName;

    @NotNull(message = "请输入满分")
    @DecimalMin(value = "0.5", message = "满分必须大于 0")
    private BigDecimal fullScore;

    private Integer sortOrder;
    /** 1启用 0停用 */
    private Integer status;
}
