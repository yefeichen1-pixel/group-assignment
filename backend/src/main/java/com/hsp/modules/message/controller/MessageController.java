package com.hsp.modules.message.controller;

import com.hsp.common.PageResult;
import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.modules.message.dto.ReplyRequest;
import com.hsp.modules.message.dto.ThreadCreateRequest;
import com.hsp.modules.message.dto.ThreadQuery;
import com.hsp.modules.message.service.MessageService;
import com.hsp.modules.message.vo.ThreadDetailVO;
import com.hsp.modules.message.vo.ThreadVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 互动留言
 */
@Tag(name = "11-互动留言")
@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    @Operation(summary = "我的留言主题（分页）")
    @GetMapping("/threads")
    public Result<PageResult<ThreadVO>> threads(ThreadQuery query) {
        return Result.ok(messageService.page(query));
    }

    @Operation(summary = "未读留言条数")
    @GetMapping("/unread-count")
    public Result<Map<String, Long>> unreadCount() {
        return Result.ok(Map.of("count", messageService.unreadCount()));
    }

    @Operation(summary = "留言详情（含全部回复，打开后清除我的未读）")
    @GetMapping("/threads/{id}")
    public Result<ThreadDetailVO> detail(@PathVariable Long id) {
        return Result.ok(messageService.detail(id));
    }

    @Operation(summary = "发起留言（家长或教师）")
    @OpLog(module = "互动留言", value = "发起留言")
    @PostMapping("/threads")
    public Result<Long> create(@Valid @RequestBody ThreadCreateRequest request) {
        return Result.ok(messageService.create(request));
    }

    @Operation(summary = "回复留言")
    @OpLog(module = "互动留言", value = "回复留言")
    @PostMapping("/threads/{id}/replies")
    public Result<Void> reply(@PathVariable Long id, @Valid @RequestBody ReplyRequest request) {
        messageService.reply(id, request);
        return Result.ok();
    }

    @Operation(summary = "关闭留言主题（教师/管理员）")
    @OpLog(module = "互动留言", value = "关闭留言")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PutMapping("/threads/{id}/close")
    public Result<Void> close(@PathVariable Long id) {
        messageService.close(id);
        return Result.ok();
    }
}
