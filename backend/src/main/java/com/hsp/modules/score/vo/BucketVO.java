package com.hsp.modules.score.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 数量统计项（分数段分布、等级分布等） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BucketVO {

    private String label;
    private Long count;
}
