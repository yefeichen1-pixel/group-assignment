package com.hsp.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 新增 / 修改班级请求 */
@Data
public class ClassSaveRequest {

    private Long id;

    /** 如：高一(1)班 */
    @NotBlank(message = "请输入班级名称")
    private String className;

    /** 如：高一 */
    @NotBlank(message = "请选择年级")
    private String gradeName;

    @NotNull(message = "请输入班号")
    private Integer classNo;

    @NotNull(message = "请输入入学年份")
    private Integer enrollmentYear;

    /** 班主任用户ID（教师） */
    private Long headTeacherId;
    private String classroom;
    private String remark;
    /** 1在读 0已毕业归档 */
    private Integer status;
}
