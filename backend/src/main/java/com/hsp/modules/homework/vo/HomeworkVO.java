package com.hsp.modules.homework.vo;

import com.hsp.common.model.Attachment;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 作业信息 */
@Data
public class HomeworkVO {

    private Long id;
    private String title;
    private String content;
    private String homeworkType;
    private Long classId;
    private String className;
    private Long subjectId;
    private String subjectName;
    private Long teacherId;
    private String teacherName;
    private Long termId;
    private LocalDateTime publishTime;
    private LocalDateTime dueTime;
    private Boolean requireUpload;
    /** PUBLISHED进行中/CLOSED已截止/FINISHED已结束 */
    private String status;
    private List<Attachment> attachments;
    private LocalDateTime createdTime;

    /** 教师 / 管理员可见的统计 */
    private Long totalStudents;
    private Long submittedCount;
    private Long unsubmittedCount;
    private Long lateCount;
    private Long reviewedCount;
    private Long pendingReviewCount;

    /** 学生 / 家长：本人（孩子）的提交情况 */
    private SubmissionVO mySubmission;
    /** NOT_SUBMITTED未提交/OVERDUE已逾期待补交/SUBMITTED已提交/LATE迟交/REVIEWED已批改 */
    private String myStatus;
    /** 当前学生是否还能提交（未结束且未被批改） */
    private Boolean canSubmit;
}
