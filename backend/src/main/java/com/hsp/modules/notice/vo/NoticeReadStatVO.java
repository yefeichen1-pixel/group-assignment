package com.hsp.modules.notice.vo;

import com.hsp.system.vo.UserVO;
import lombok.Data;

import java.util.List;

/** 通知阅读统计 */
@Data
public class NoticeReadStatVO {

    private Long noticeId;
    /** 应读人数 */
    private Long recipientCount;
    /** 已读人数 */
    private Long readCount;
    /** 阅读率（0-100，保留一位小数） */
    private Double readRate;
    /** 尚未阅读的人员名单 */
    private List<UserVO> unreadUsers;
}
