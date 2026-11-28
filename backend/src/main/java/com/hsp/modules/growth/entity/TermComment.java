package com.hsp.modules.growth.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 学期评语（班主任撰写，发布后家长学生可见）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("term_comment")
public class TermComment extends BaseEntity {

    private Long studentId;
    private Long termId;
    /** 撰写教师ID */
    private Long teacherId;
    private String content;
    /** DRAFT草稿/PUBLISHED已发布 */
    private String status;
    private LocalDateTime publishTime;
}
