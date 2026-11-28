package com.hsp.modules.score.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 单科成绩（含排名与班级/年级平均分对比） */
@Data
public class SubjectScoreVO {

    private Long subjectId;
    private String subjectName;
    private BigDecimal fullScore;
    /** 得分，缺考时为 null */
    private BigDecimal score;
    /** 得分率（0-100） */
    private Double scoreRate;
    private Integer classRank;
    private Integer gradeRank;
    private BigDecimal classAvg;
    private BigDecimal gradeAvg;
    /** 是否缺考 / 未录入 */
    private Boolean absent;
    private String remark;
}
