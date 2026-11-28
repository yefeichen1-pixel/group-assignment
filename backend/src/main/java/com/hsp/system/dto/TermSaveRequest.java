package com.hsp.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/** 新增 / 修改学期请求 */
@Data
public class TermSaveRequest {

    private Long id;

    /** 如：2026-2027学年第一学期 */
    @NotBlank(message = "请输入学期名称")
    private String termName;

    /** 如：2026-2027 */
    @NotBlank(message = "请输入学年")
    private String schoolYear;

    /** 1第一学期 2第二学期 */
    @NotNull(message = "请选择学期类型")
    private Integer termType;

    @NotNull(message = "请选择开学日期")
    private LocalDate startDate;

    @NotNull(message = "请选择结束日期")
    private LocalDate endDate;
}
