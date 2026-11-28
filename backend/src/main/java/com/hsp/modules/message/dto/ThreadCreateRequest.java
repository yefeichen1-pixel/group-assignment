package com.hsp.modules.message.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 发起留言请求 */
@Data
public class ThreadCreateRequest {

    @NotBlank(message = "请输入留言主题")
    @Size(max = 200, message = "主题不能超过 200 个字符")
    private String title;

    /** CONSULT/SUGGEST/HELP/THANKS/OTHER */
    @NotBlank(message = "请选择留言分类")
    private String category;

    /** 教师发起时必填：关联学生（用于确定家长） */
    private Long studentId;

    /** 家长发起时可选：接收教师，默认班主任 */
    private Long teacherId;

    @NotBlank(message = "请输入留言内容")
    @Size(max = 2000, message = "留言内容不能超过 2000 个字符")
    private String content;
}
