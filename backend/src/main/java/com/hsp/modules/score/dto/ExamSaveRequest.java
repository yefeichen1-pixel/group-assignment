package com.hsp.modules.score.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/** 新增 / 修改考试请求 */
@Data
public class ExamSaveRequest {

    private Long id;

    @NotBlank(message = "请输入考试名称")
    private String examName;

    @NotNull(message = "请选择所属学期")
    private Long termId;

    @NotBlank(message = "请选择参考年级")
    private String gradeName;

    /** MONTHLY/MIDTERM/FINAL/MOCK/OTHER */
    @NotBlank(message = "请选择考试类型")
    private String examType;

    @NotNull(message = "请选择考试日期")
    private LocalDate examDate;

    private String description;
}
