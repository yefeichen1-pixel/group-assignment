package com.hsp.modules.message.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 留言主题详情：主题信息 + 全部回复 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ThreadDetailVO {

    private ThreadVO thread;
    private List<ReplyVO> replies;
}
