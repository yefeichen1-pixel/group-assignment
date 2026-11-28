package com.hsp.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 课程科目表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("subject")
public class Subject extends BaseEntity {

    private String subjectName;
    /** 满分 */
    private BigDecimal fullScore;
    private Integer sortOrder;
    /** 1启用 0停用 */
    private Integer status;
}
