package com.hsp.system.controller;

import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.system.dto.SubjectSaveRequest;
import com.hsp.system.dto.TeachingSaveRequest;
import com.hsp.system.dto.TermSaveRequest;
import com.hsp.system.entity.Subject;
import com.hsp.system.entity.Term;
import com.hsp.system.service.SubjectService;
import com.hsp.system.service.TeachingService;
import com.hsp.system.service.TermService;
import com.hsp.system.vo.TeachingVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 基础数据管理（学校管理员）：科目、学年学期、教师任课安排
 */
@Tag(name = "12-基础数据管理")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@RequireRole(Role.ADMIN)
public class AdminBaseDataController {

    private final SubjectService subjectService;
    private final TermService termService;
    private final TeachingService teachingService;

    // ------------------------------ 科目 ------------------------------

    @Operation(summary = "科目列表")
    @GetMapping("/subjects")
    public Result<List<Subject>> subjects() {
        return Result.ok(subjectService.listAll());
    }

    @Operation(summary = "新增科目")
    @OpLog(module = "科目管理", value = "新增科目")
    @PostMapping("/subjects")
    public Result<Long> createSubject(@Valid @RequestBody SubjectSaveRequest request) {
        return Result.ok(subjectService.save(request));
    }

    @Operation(summary = "修改科目")
    @OpLog(module = "科目管理", value = "修改科目")
    @PutMapping("/subjects/{id}")
    public Result<Long> updateSubject(@PathVariable Long id, @Valid @RequestBody SubjectSaveRequest request) {
        request.setId(id);
        return Result.ok(subjectService.save(request));
    }

    @Operation(summary = "删除科目")
    @OpLog(module = "科目管理", value = "删除科目")
    @DeleteMapping("/subjects/{id}")
    public Result<Void> deleteSubject(@PathVariable Long id) {
        subjectService.delete(id);
        return Result.ok();
    }

    // ------------------------------ 学期 ------------------------------

    @Operation(summary = "学期列表")
    @GetMapping("/terms")
    public Result<List<Term>> terms() {
        return Result.ok(termService.listAll());
    }

    @Operation(summary = "新增学期")
    @OpLog(module = "学期管理", value = "新增学期")
    @PostMapping("/terms")
    public Result<Long> createTerm(@Valid @RequestBody TermSaveRequest request) {
        return Result.ok(termService.save(request));
    }

    @Operation(summary = "修改学期")
    @OpLog(module = "学期管理", value = "修改学期")
    @PutMapping("/terms/{id}")
    public Result<Long> updateTerm(@PathVariable Long id, @Valid @RequestBody TermSaveRequest request) {
        request.setId(id);
        return Result.ok(termService.save(request));
    }

    @Operation(summary = "删除学期")
    @OpLog(module = "学期管理", value = "删除学期")
    @DeleteMapping("/terms/{id}")
    public Result<Void> deleteTerm(@PathVariable Long id) {
        termService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "设为当前学期")
    @OpLog(module = "学期管理", value = "设为当前学期")
    @PutMapping("/terms/{id}/current")
    public Result<Void> setCurrentTerm(@PathVariable Long id) {
        termService.setCurrent(id);
        return Result.ok();
    }

    // ------------------------------ 任课安排 ------------------------------

    @Operation(summary = "任课安排列表")
    @GetMapping("/teachings")
    public Result<List<TeachingVO>> teachings(@RequestParam(required = false) Long classId,
                                              @RequestParam(required = false) Long teacherId) {
        if (classId == null && teacherId == null) {
            return Result.ok(teachingService.list(null, null));
        }
        return Result.ok(teachingService.list(classId, teacherId));
    }

    @Operation(summary = "保存班级任课安排（整体替换该班级）")
    @OpLog(module = "任课管理", value = "保存任课安排")
    @PostMapping("/teachings")
    public Result<Void> saveTeachings(@Valid @RequestBody TeachingSaveRequest request) {
        teachingService.saveForClass(request);
        return Result.ok();
    }

    @Operation(summary = "删除任课记录")
    @OpLog(module = "任课管理", value = "删除任课记录")
    @DeleteMapping("/teachings/{id}")
    public Result<Void> deleteTeaching(@PathVariable Long id) {
        teachingService.delete(id);
        return Result.ok();
    }
}
