package com.hsp.modules.growth.vo;

import com.hsp.modules.score.vo.BucketVO;
import com.hsp.system.vo.UserVO;
import lombok.Data;

import java.util.List;

/** 成长档案总览 */
@Data
public class GrowthOverviewVO {

    private UserVO student;
    /** 记录总数 */
    private Long totalRecords;
    /** 各维度记录数 */
    private List<BucketVO> categoryCounts;
    /** 最近记录（时间倒序，最多 8 条） */
    private List<GrowthRecordVO> latestRecords;
    /** 学期评语（家长学生仅见已发布） */
    private List<TermCommentVO> comments;
}
