package com.hsp.modules.score.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 班级成绩表的一行 */
@Data
public class ClassScoreRowVO {

    private Long studentId;
    private String studentNo;
    private String studentName;
    private List<SubjectScoreVO> subjects;
    private BigDecimal totalScore;
    private Integer classRank;
    private Integer gradeRank;
}
