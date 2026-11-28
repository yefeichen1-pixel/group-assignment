package com.hsp.system.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 班级信息 */
@Data
public class ClazzVO {

    private Long id;
    private String className;
    private String gradeName;
    private Integer classNo;
    private Integer enrollmentYear;
    private Long headTeacherId;
    private String headTeacherName;
    private String classroom;
    /** 学生人数 */
    private Long studentCount;
    private Integer status;
    private String remark;
    private LocalDateTime createdTime;
}
