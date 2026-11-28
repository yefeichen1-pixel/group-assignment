package com.hsp.system.controller;

import com.hsp.common.PageResult;
import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.system.entity.Notification;
import com.hsp.system.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 通知中心（站内消息）
 */
@Tag(name = "04-通知中心")
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "我的消息（分页，unreadOnly=仅未读，notifType=类型过滤）")
    @GetMapping
    public Result<PageResult<Notification>> page(@RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "10") int size,
                                                 @RequestParam(required = false) Boolean unreadOnly,
                                                 @RequestParam(required = false) String notifType) {
        return Result.ok(notificationService.page(page, size, unreadOnly, notifType));
    }

    @Operation(summary = "未读消息数")
    @GetMapping("/unread-count")
    public Result<Map<String, Long>> unreadCount() {
        return Result.ok(Map.of("count", notificationService.unreadCount()));
    }

    @Operation(summary = "全部标记为已读")
    @OpLog(module = "通知中心", value = "全部已读", saveParams = false)
    @PutMapping("/read-all")
    public Result<Void> readAll() {
        notificationService.readAll();
        return Result.ok();
    }

    @Operation(summary = "标记单条已读")
    @PutMapping("/{id}/read")
    public Result<Void> read(@PathVariable Long id) {
        notificationService.read(id);
        return Result.ok();
    }

    @Operation(summary = "删除消息")
    @OpLog(module = "通知中心", value = "删除消息", saveParams = false)
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        notificationService.delete(id);
        return Result.ok();
    }
}
