package com.hsp.modules.growth.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 成长档案记录（参考综合素质评价五个维度 + 获奖荣誉）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("growth_record")
public class GrowthRecord extends BaseEntity {

    private Long studentId;
    /** 班级ID（冗余） */
    private Long classId;
    /** MORAL思想品德/ACADEMIC学业水平/HEALTH身心健康/ART艺术素养/PRACTICE社会实践/HONOR获奖荣誉 */
    private String category;
    private String title;
    private String content;
    private LocalDate recordDate;
    private Long termId;
    /** 记录教师ID */
    private Long recorderId;
    /** 附件列表 JSON 数组字符串，如证书照片 */
    private String attachments;
}
