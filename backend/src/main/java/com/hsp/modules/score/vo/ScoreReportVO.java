package com.hsp.modules.score.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 学情报告：平台根据成绩与排名自动生成的分析结论 */
@Data
public class ScoreReportVO {

    private Long studentId;
    private String studentNo;
    private String studentName;
    private String className;
    private Long examId;
    private String examName;
    private LocalDate examDate;
    private BigDecimal totalScore;
    private BigDecimal maxTotal;
    private Double totalRate;
    /** 成绩等级：优秀/良好/中等/有待提高/需重点关注 */
    private String level;
    private Integer classRank;
    private Integer gradeRank;
    private Long classSize;
    private Long gradeSize;
    private String previousExamName;
    /** 与上次考试相比，年级名次变化（正数表示进步） */
    private Integer rankChange;
    private List<SubjectScoreVO> subjects;
    private List<String> strengths;
    private List<String> weaknesses;
    /** 分析结论（文字段落） */
    private List<String> paragraphs;
    private List<String> suggestions;
}
