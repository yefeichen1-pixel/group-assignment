package com.hsp.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 班级表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("clazz")
public class Clazz extends BaseEntity {

    private String className;
    private String gradeName;
    private Integer classNo;
    private Integer enrollmentYear;
    /** 班主任用户ID */
    private Long headTeacherId;
    private String classroom;
    /** 1在读 0已毕业归档 */
    private Integer status;
    private String remark;
}
