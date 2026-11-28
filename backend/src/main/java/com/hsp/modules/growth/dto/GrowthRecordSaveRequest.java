package com.hsp.modules.growth.dto;

import com.hsp.common.model.Attachment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/** 新增 / 修改成长记录请求 */
@Data
public class GrowthRecordSaveRequest {

    private Long id;

    @NotNull(message = "请选择学生")
    private Long studentId;

    /** MORAL/ACADEMIC/HEALTH/ART/PRACTICE/HONOR */
    @NotBlank(message = "请选择记录维度")
    private String category;

    @NotBlank(message = "请输入记录标题")
    @Size(max = 200, message = "标题不能超过 200 个字符")
    private String title;

    @NotBlank(message = "请输入记录内容")
    @Size(max = 5000, message = "记录内容不能超过 5000 个字符")
    private String content;

    @NotNull(message = "请选择记录日期")
    private LocalDate recordDate;

    /** 所属学期，不传则为当前学期 */
    private Long termId;

    private List<Attachment> attachments;
}
