package com.hsp.modules.growth.vo;

import com.hsp.common.model.Attachment;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 成长记录 */
@Data
public class GrowthRecordVO {

    private Long id;
    private Long studentId;
    private String studentNo;
    private String studentName;
    private Long classId;
    private String className;
    /** MORAL/ACADEMIC/HEALTH/ART/PRACTICE/HONOR */
    private String category;
    private String categoryName;
    private String title;
    private String content;
    private LocalDate recordDate;
    private Long termId;
    private Long recorderId;
    private String recorderName;
    private List<Attachment> attachments;
    private LocalDateTime createdTime;
}
