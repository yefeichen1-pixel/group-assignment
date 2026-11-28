package com.hsp.modules.score.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 成绩总分统计（发布考试时统一计算）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("score_total")
public class ScoreTotal extends BaseEntity {

    private Long examId;
    private Long studentId;
    private Long classId;
    /** 已录入成绩的科目数 */
    private Integer subjectCount;
    private BigDecimal totalScore;
    private Integer classRank;
    private Integer gradeRank;
}
