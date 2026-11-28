package com.hsp.modules.homework.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 作业提交（学生提交 + 教师批改）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("homework_submission")
public class HomeworkSubmission extends BaseEntity {

    private Long homeworkId;
    private Long studentId;
    /** 文字作答内容 */
    private String content;
    /** 附件列表 JSON 数组字符串 */
    private String attachments;
    private LocalDateTime submitTime;
    /** 1迟交 0否 */
    private Integer isLate;
    /** SUBMITTED待批改/REVIEWED已批改 */
    private String reviewStatus;
    /** 评定等级：A优/B良/C中/D待改进 */
    private String gradeLevel;
    private String teacherComment;
    private LocalDateTime reviewTime;
    private Long reviewerId;
}
