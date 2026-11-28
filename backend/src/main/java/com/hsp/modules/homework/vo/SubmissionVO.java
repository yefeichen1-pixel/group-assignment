package com.hsp.modules.homework.vo;

import com.hsp.common.model.Attachment;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 作业提交信息 */
@Data
public class SubmissionVO {

    private Long id;
    private Long homeworkId;
    private Long studentId;
    private String studentNo;
    private String studentName;
    private String content;
    private List<Attachment> attachments;
    private LocalDateTime submitTime;
    /** 是否迟交 */
    private Boolean isLate;
    /** SUBMITTED待批改/REVIEWED已批改 */
    private String reviewStatus;
    /** A/B/C/D */
    private String gradeLevel;
    private String teacherComment;
    private LocalDateTime reviewTime;
    private Long reviewerId;
    private String reviewerName;
}
