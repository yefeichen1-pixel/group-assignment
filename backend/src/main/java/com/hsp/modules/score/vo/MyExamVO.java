package com.hsp.modules.score.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 某次考试中一名学生的完整成绩 */
@Data
public class MyExamVO {

    private ExamVO exam;
    private List<SubjectScoreVO> subjects;
    private BigDecimal totalScore;
    /** 已录入科目的满分合计 */
    private BigDecimal maxTotal;
    /** 总分得分率（0-100） */
    private Double totalRate;
    private Integer subjectCount;
    private Integer classRank;
    private Integer gradeRank;
    private Long classSize;
    private Long gradeSize;
    private BigDecimal classAvgTotal;
    private BigDecimal gradeAvgTotal;
}
