package com.hsp.modules.score.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 班级成绩分析报告 */
@Data
public class ClassAnalysisVO {

    private ExamVO exam;
    private Long classId;
    private String className;
    /** 有成绩的学生数 */
    private Integer studentCount;
    /** 缺考人次 */
    private Long absentCount;
    private List<SubjectStatVO> subjects;
    private StatVO totalStat;
    /** 总分得分率分布（每 10% 一段） */
    private List<BucketVO> distribution;
    /** 总分等级分布 */
    private List<BucketVO> levelDistribution;
    /** 班级前十 */
    private List<StudentTotalVO> topStudents;
    /** 需重点关注的学生 */
    private List<StudentTotalVO> attentionStudents;
    /** 本班平均总分在年级各班中的名次 */
    private Integer classAvgRank;
    private Integer classCountInGrade;
    private BigDecimal gradeAvgTotal;
}
