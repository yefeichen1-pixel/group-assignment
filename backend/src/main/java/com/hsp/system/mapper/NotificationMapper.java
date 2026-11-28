package com.hsp.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hsp.system.entity.Notification;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {

    /** 批量插入站内消息（发布通知时接收人较多） */
    @Insert("<script>" +
            "INSERT INTO notification (user_id, title, content, notif_type, biz_id, link, is_read, created_time) VALUES " +
            "<foreach collection='list' item='n' separator=','>" +
            "(#{n.userId}, #{n.title}, #{n.content}, #{n.notifType}, #{n.bizId}, #{n.link}, 0, NOW())" +
            "</foreach>" +
            "</script>")
    int insertBatch(@Param("list") List<Notification> list);
}
