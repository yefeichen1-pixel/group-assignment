package com.hsp.modules.homework.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 教师批改请求 */
@Data
public class HomeworkReviewRequest {

    /** A优/B良/C中/D待改进 */
    @NotBlank(message = "请选择评定等级")
    private String gradeLevel;

    @Size(max = 500, message = "评语不能超过 500 个字符")
    private String teacherComment;
}
