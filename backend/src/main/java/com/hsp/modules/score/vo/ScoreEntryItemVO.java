package com.hsp.modules.score.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** 成绩录入页面的一行：学生 + 该科成绩 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScoreEntryItemVO {

    private Long studentId;
    private String studentNo;
    private String studentName;
    private BigDecimal score;
    private String remark;
    private Integer classRank;
    private Integer gradeRank;
}
