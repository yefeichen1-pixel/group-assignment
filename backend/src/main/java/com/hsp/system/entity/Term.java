package com.hsp.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 学年学期表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("term")
public class Term extends BaseEntity {

    /** 如：2026-2027学年第一学期 */
    private String termName;
    /** 如：2026-2027 */
    private String schoolYear;
    /** 1第一学期 2第二学期 */
    private Integer termType;
    private LocalDate startDate;
    private LocalDate endDate;
    /** 1当前学期 0否 */
    private Integer isCurrent;
}
