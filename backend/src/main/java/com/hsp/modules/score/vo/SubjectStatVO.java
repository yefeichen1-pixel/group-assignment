package com.hsp.modules.score.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 单科成绩统计 */
@Data
public class SubjectStatVO {

    private Long subjectId;
    private String subjectName;
    private BigDecimal fullScore;
    /** 平均分 */
    private Double avg;
    private BigDecimal max;
    private BigDecimal min;
    /** 实考人数 */
    private Integer count;
    /** 缺考人数 */
    private Long absentCount;
    /** 及格率（≥60% 满分，0-100） */
    private Double passRate;
    /** 优秀率（≥85% 满分，0-100） */
    private Double excellentRate;
    /** 年级平均分 */
    private Double gradeAvg;
    /** 本班平均分在年级各班中的名次 */
    private Integer avgRankInGrade;
}
