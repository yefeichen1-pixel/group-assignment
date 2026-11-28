package com.hsp.modules.score.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 单科成绩
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("score")
public class Score extends BaseEntity {

    private Long examId;
    private Long studentId;
    /** 班级ID（冗余，便于按班统计） */
    private Long classId;
    private Long subjectId;
    /** 得分，null 表示缺考 / 未录入 */
    private BigDecimal score;
    private Integer classRank;
    private Integer gradeRank;
    /** 备注：缺考 / 免考等 */
    private String remark;
}
