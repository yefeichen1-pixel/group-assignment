package com.hsp.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hsp.common.PageResult;
import com.hsp.security.UserContext;
import com.hsp.system.entity.Notification;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 站内消息服务（通知中心）：新通知、新作业、审批结果、留言回复等实时提醒
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    public static final String TYPE_NOTICE = "NOTICE";
    public static final String TYPE_HOMEWORK = "HOMEWORK";
    public static final String TYPE_LEAVE = "LEAVE";
    public static final String TYPE_MESSAGE = "MESSAGE";
    public static final String TYPE_SCORE = "SCORE";
    public static final String TYPE_SYSTEM = "SYSTEM";

    private final NotificationMapper notificationMapper;

    /** 给单个用户发送消息 */
    public void push(Long userId, String type, String title, String content, String link, Long bizId) {
        if (userId == null) {
            return;
        }
        notificationMapper.insert(build(userId, type, title, content, link, bizId));
    }

    /**
     * 给一批用户发送消息。
     *
     * @param linkTemplate 跳转路由模板，其中的 {r} 会替换为接收人角色的小写形式
     *                     （student / parent / teacher / admin），例如 "/{r}/notice/5"
     */
    public void pushTo(Collection<User> users, String type, String title, String content,
                       String linkTemplate, Long bizId) {
        if (users == null || users.isEmpty()) {
            return;
        }
        List<Notification> list = new ArrayList<>();
        for (User user : users) {
            String link = linkTemplate == null ? null
                    : linkTemplate.replace("{r}", user.getRole().toLowerCase());
            list.add(build(user.getId(), type, title, content, link, bizId));
        }
        notificationMapper.insertBatch(list);
    }

    private Notification build(Long userId, String type, String title, String content, String link, Long bizId) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setNotifType(type);
        n.setTitle(cut(title, 100));
        n.setContent(cut(content, 500));
        n.setLink(link);
        n.setBizId(bizId);
        n.setIsRead(0);
        return n;
    }

    private String cut(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() > max ? text.substring(0, max) : text;
    }

    public long unreadCount() {
        Long count = notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, UserContext.getUserId())
                .eq(Notification::getIsRead, 0));
        return count == null ? 0 : count;
    }

    /** 我的消息（分页，可只看未读、按类型过滤） */
    public PageResult<Notification> page(int page, int size, Boolean unreadOnly, String notifType) {
        Page<Notification> p = notificationMapper.selectPage(
                new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100)),
                Wrappers.<Notification>lambdaQuery()
                        .eq(Notification::getUserId, UserContext.getUserId())
                        .eq(Boolean.TRUE.equals(unreadOnly), Notification::getIsRead, 0)
                        .eq(notifType != null && !notifType.isBlank(), Notification::getNotifType, notifType)
                        .orderByDesc(Notification::getId));
        return PageResult.of(p);
    }

    /** 全部标记为已读 */
    public void readAll() {
        notificationMapper.update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getUserId, UserContext.getUserId())
                .eq(Notification::getIsRead, 0)
                .set(Notification::getIsRead, 1)
                .set(Notification::getReadTime, LocalDateTime.now()));
    }

    /** 标记单条已读 */
    public void read(Long id) {
        notificationMapper.update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getId, id)
                .eq(Notification::getUserId, UserContext.getUserId())
                .set(Notification::getIsRead, 1)
                .set(Notification::getReadTime, LocalDateTime.now()));
    }

    public void delete(Long id) {
        notificationMapper.delete(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getId, id)
                .eq(Notification::getUserId, UserContext.getUserId()));
    }
}
