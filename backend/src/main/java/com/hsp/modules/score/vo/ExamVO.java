package com.hsp.modules.score.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 考试信息 */
@Data
public class ExamVO {

    private Long id;
    private String examName;
    private Long termId;
    private String termName;
    private String gradeName;
    private String examType;
    private LocalDate examDate;
    /** ENTRY录入中/PUBLISHED已发布/ARCHIVED已归档 */
    private String status;
    private String description;
    private Long createdBy;
    private LocalDateTime createdTime;
}
