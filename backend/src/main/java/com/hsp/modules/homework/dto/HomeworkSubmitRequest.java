package com.hsp.modules.homework.dto;

import com.hsp.common.model.Attachment;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 学生提交作业请求 */
@Data
public class HomeworkSubmitRequest {

    /** 文字作答内容 */
    @Size(max = 5000, message = "作答内容不能超过 5000 个字符")
    private String content;

    private List<Attachment> attachments;
}
