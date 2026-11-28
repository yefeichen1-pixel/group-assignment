package com.hsp.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.CreateOnlyEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 教师任课关系表：某位教师教某个班的某门课
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teacher_subject_class")
public class Teaching extends CreateOnlyEntity {

    private Long teacherId;
    private Long subjectId;
    private Long classId;
}
