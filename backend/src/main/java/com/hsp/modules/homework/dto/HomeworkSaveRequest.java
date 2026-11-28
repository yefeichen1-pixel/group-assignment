package com.hsp.modules.homework.dto;

import com.hsp.common.model.Attachment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 新增 / 修改作业请求 */
@Data
public class HomeworkSaveRequest {

    private Long id;

    @NotBlank(message = "请输入作业标题")
    @Size(max = 200, message = "作业标题不能超过 200 个字符")
    private String title;

    @NotBlank(message = "请输入作业内容与要求")
    @Size(max = 10000, message = "作业内容不能超过 10000 个字符")
    private String content;

    /** DAILY/WEEKEND/HOLIDAY/PRACTICE，默认 DAILY */
    private String homeworkType;

    @NotNull(message = "请选择班级")
    private Long classId;

    @NotNull(message = "请选择科目")
    private Long subjectId;

    @NotNull(message = "请选择截止时间")
    private LocalDateTime dueTime;

    /** 是否要求上传附件 */
    private Boolean requireUpload;

    private List<Attachment> attachments;
}
