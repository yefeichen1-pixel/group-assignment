package com.hsp.modules.growth.dto;

import com.hsp.common.dto.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 成长档案查询条件 */
@Data
@EqualsAndHashCode(callSuper = true)
public class GrowthQuery extends PageParam {

    /** 学生ID（学生/家长无需传入，自动取本人或孩子） */
    private Long studentId;
    /** 按班级筛选（教师 / 管理员） */
    private Long classId;
    /** MORAL/ACADEMIC/HEALTH/ART/PRACTICE/HONOR */
    private String category;
    private Long termId;
    private String keyword;
}
