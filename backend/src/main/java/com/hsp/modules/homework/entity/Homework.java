package com.hsp.modules.homework.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 作业（教师推送）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("homework")
public class Homework extends BaseEntity {

    private String title;
    private String content;
    /** DAILY日常/WEEKEND周末/HOLIDAY假期/PRACTICE实践 */
    private String homeworkType;
    private Long classId;
    private Long subjectId;
    private Long teacherId;
    private Long termId;
    private LocalDateTime publishTime;
    private LocalDateTime dueTime;
    /** 1要求上传附件 0否 */
    private Integer requireUpload;
    /** PUBLISHED进行中/CLOSED已截止（可补交，记为迟交）/FINISHED已结束 */
    private String status;
    /** 附件列表 JSON 数组字符串 */
    private String attachments;
}
