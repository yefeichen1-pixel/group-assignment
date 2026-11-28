package com.hsp.system.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 任课关系信息 */
@Data
public class TeachingVO {

    private Long id;
    private Long teacherId;
    private String teacherName;
    private Long subjectId;
    private String subjectName;
    private Long classId;
    private String className;
    /** 该教师是否为该班班主任 */
    private Boolean headTeacher;
    private LocalDateTime createdTime;
}
