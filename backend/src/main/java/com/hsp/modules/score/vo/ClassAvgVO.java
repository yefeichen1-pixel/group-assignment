package com.hsp.modules.score.vo;

import lombok.Data;

import java.util.LinkedHashMap;

/** 年级各班平均分对比 */
@Data
public class ClassAvgVO {

    private Long classId;
    private String className;
    /** 科目名 → 平均分 */
    private LinkedHashMap<String, Double> subjectAvgs = new LinkedHashMap<>();
    /** 平均总分 */
    private Double avgTotal;
    /** 平均总分在年级的名次 */
    private Integer rank;
}
