package com.hsp.modules.growth.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 新增 / 修改学期评语请求 */
@Data
public class TermCommentSaveRequest {

    private Long id;

    @NotNull(message = "请选择学生")
    private Long studentId;

    @NotNull(message = "请选择学期")
    private Long termId;

    @NotBlank(message = "请输入评语内容")
    @Size(max = 5000, message = "评语内容不能超过 5000 个字符")
    private String content;

    /** true：保存并发布；false/null：保存为草稿 */
    private Boolean publish;
}
