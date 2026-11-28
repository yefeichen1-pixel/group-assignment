package com.hsp.modules.score.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 学生总分（用于排行榜 / 重点关注名单） */
@Data
public class StudentTotalVO {

    private Long studentId;
    private String studentNo;
    private String studentName;
    private BigDecimal totalScore;
    /** 总分得分率（0-100） */
    private Double totalRate;
    private Integer classRank;
    private Integer gradeRank;
    /** 缺考科目数 */
    private Integer absentSubjects;
    /** 未达及格线（60%）的科目数 */
    private Integer weakSubjects;
    /** 入选重点关注名单的原因 */
    private String reason;
}
