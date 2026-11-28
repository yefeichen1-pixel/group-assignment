package com.hsp.modules.notice.controller;

import com.hsp.common.PageResult;
import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.modules.notice.dto.NoticeQuery;
import com.hsp.modules.notice.dto.NoticeSaveRequest;
import com.hsp.modules.notice.service.NoticeService;
import com.hsp.modules.notice.vo.NoticeReadStatVO;
import com.hsp.modules.notice.vo.NoticeVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 通知发布
 */
@Tag(name = "05-通知发布")
@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @Operation(summary = "收件箱：我需要阅读的通知（分页）")
    @GetMapping
    public Result<PageResult<NoticeVO>> inbox(NoticeQuery query) {
        return Result.ok(noticeService.inbox(query));
    }

    @Operation(summary = "我发布的通知（教师/管理员，含草稿与阅读统计）")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @GetMapping("/mine")
    public Result<PageResult<NoticeVO>> mine(NoticeQuery query) {
        return Result.ok(noticeService.mine(query));
    }

    @Operation(summary = "未读通知数")
    @GetMapping("/unread-count")
    public Result<Map<String, Long>> unreadCount() {
        return Result.ok(Map.of("count", noticeService.unreadCount()));
    }

    @Operation(summary = "通知详情（接收人打开即记为已读）")
    @GetMapping("/{id}")
    public Result<NoticeVO> detail(@PathVariable Long id) {
        return Result.ok(noticeService.detail(id));
    }

    @Operation(summary = "阅读统计与未读名单（发布者）")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @GetMapping("/{id}/read-stats")
    public Result<NoticeReadStatVO> readStats(@PathVariable Long id) {
        return Result.ok(noticeService.readStats(id));
    }

    @Operation(summary = "新增通知（publish=true 直接发布）")
    @OpLog(module = "通知管理", value = "新增通知")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PostMapping
    public Result<Long> create(@Valid @RequestBody NoticeSaveRequest request) {
        return Result.ok(noticeService.save(request));
    }

    @Operation(summary = "修改通知")
    @OpLog(module = "通知管理", value = "修改通知")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PutMapping("/{id}")
    public Result<Long> update(@PathVariable Long id, @Valid @RequestBody NoticeSaveRequest request) {
        request.setId(id);
        return Result.ok(noticeService.save(request));
    }

    @Operation(summary = "发布草稿并通知接收人")
    @OpLog(module = "通知管理", value = "发布通知")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PutMapping("/{id}/publish")
    public Result<Void> publish(@PathVariable Long id) {
        noticeService.publish(id);
        return Result.ok();
    }

    @Operation(summary = "撤回通知")
    @OpLog(module = "通知管理", value = "撤回通知")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PutMapping("/{id}/withdraw")
    public Result<Void> withdraw(@PathVariable Long id) {
        noticeService.withdraw(id);
        return Result.ok();
    }

    @Operation(summary = "置顶 / 取消置顶")
    @OpLog(module = "通知管理", value = "置顶通知")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PutMapping("/{id}/top")
    public Result<Void> top(@PathVariable Long id, @RequestParam boolean top) {
        noticeService.top(id, top);
        return Result.ok();
    }

    @Operation(summary = "催阅：提醒未读人员，返回提醒人数")
    @OpLog(module = "通知管理", value = "催阅通知")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PostMapping("/{id}/remind")
    public Result<Integer> remind(@PathVariable Long id) {
        return Result.ok(noticeService.remind(id));
    }

    @Operation(summary = "删除通知")
    @OpLog(module = "通知管理", value = "删除通知")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        noticeService.delete(id);
        return Result.ok();
    }
}
