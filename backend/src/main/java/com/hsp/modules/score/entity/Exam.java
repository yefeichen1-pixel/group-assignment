package com.hsp.modules.score.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 考试
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("exam")
public class Exam extends BaseEntity {

    private String examName;
    private Long termId;
    /** 参考年级，如：高一 */
    private String gradeName;
    /** MONTHLY月考/MIDTERM期中/FINAL期末/MOCK模拟/OTHER其他 */
    private String examType;
    private LocalDate examDate;
    /** ENTRY录入中/PUBLISHED已发布/ARCHIVED已归档 */
    private String status;
    private String description;
    private Long createdBy;
}
