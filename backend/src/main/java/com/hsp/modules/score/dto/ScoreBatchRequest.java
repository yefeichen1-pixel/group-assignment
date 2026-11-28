package com.hsp.modules.score.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 成绩批量录入请求 */
@Data
public class ScoreBatchRequest {

    @NotNull(message = "请选择考试")
    private Long examId;

    @NotNull(message = "请选择班级")
    private Long classId;

    @NotNull(message = "请选择科目")
    private Long subjectId;

    @Valid
    @NotEmpty(message = "没有需要保存的成绩")
    private List<Item> items;

    @Data
    public static class Item {

        @NotNull(message = "学生不能为空")
        private Long studentId;

        /** 得分；传 null 表示清除该学生的成绩 */
        private BigDecimal score;

        /** 备注：缺考 / 免考等 */
        private String remark;
    }
}
