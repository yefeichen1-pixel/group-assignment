package com.hsp.system.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/** 保存班级任课安排请求：整体替换该班级的任课关系 */
@Data
public class TeachingSaveRequest {

    @NotNull(message = "请选择班级")
    private Long classId;

    @NotEmpty(message = "请至少添加一条任课安排")
    @Valid
    private List<Item> items;

    @Data
    public static class Item {

        @NotNull(message = "请选择教师")
        private Long teacherId;

        @NotNull(message = "请选择科目")
        private Long subjectId;
    }
}
