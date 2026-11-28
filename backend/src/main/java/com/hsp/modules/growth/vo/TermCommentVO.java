package com.hsp.modules.growth.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 学期评语 */
@Data
public class TermCommentVO {

    private Long id;
    private Long studentId;
    private String studentNo;
    private String studentName;
    private Long classId;
    private String className;
    private Long termId;
    private String termName;
    private Long teacherId;
    private String teacherName;
    private String content;
    /** DRAFT草稿/PUBLISHED已发布 */
    private String status;
    private LocalDateTime publishTime;
    private LocalDateTime createdTime;
}
