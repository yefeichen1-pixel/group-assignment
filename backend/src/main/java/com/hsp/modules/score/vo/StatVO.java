package com.hsp.modules.score.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 总分统计 */
@Data
public class StatVO {

    private Double avg;
    private BigDecimal max;
    private BigDecimal min;
    private Integer count;
    private BigDecimal fullScore;
}
