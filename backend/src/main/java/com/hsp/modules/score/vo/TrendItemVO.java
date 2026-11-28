package com.hsp.modules.score.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 成绩趋势中的一个数据点 */
@Data
public class TrendItemVO {

    private Long examId;
    private String examName;
    private LocalDate examDate;
    private BigDecimal totalScore;
    private Integer classRank;
    private Integer gradeRank;
    private BigDecimal classAvgTotal;
    /** 按单科查询时的得分与排名 */
    private BigDecimal subjectScore;
    private Integer subjectClassRank;
    private Integer subjectGradeRank;
}
