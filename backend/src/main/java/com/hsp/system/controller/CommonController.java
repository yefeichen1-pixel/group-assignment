package com.hsp.system.controller;

import com.hsp.common.Result;
import com.hsp.common.BusinessException;
import com.hsp.common.enums.Role;
import com.hsp.modules.message.service.MessageService;
import com.hsp.modules.notice.service.NoticeService;
import com.hsp.security.LoginUser;
import com.hsp.security.UserContext;
import com.hsp.system.dto.TeachingSaveRequest;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.Subject;
import com.hsp.system.entity.Term;
import com.hsp.system.entity.User;
import com.hsp.system.service.ClazzService;
import com.hsp.system.service.NotificationService;
import com.hsp.system.service.SubjectService;
import com.hsp.system.service.TeachingService;
import com.hsp.system.service.TermService;
import com.hsp.system.service.UserService;
import com.hsp.system.vo.ClazzVO;
import com.hsp.system.vo.TeachingVO;
import com.hsp.system.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 公共数据接口：下拉框、选择器用的基础数据。返回范围按当前登录角色自动收敛。
 */
@Tag(name = "02-公共数据")
@RestController
@RequestMapping("/api/common")
@RequiredArgsConstructor
public class CommonController {

    private final ClazzService clazzService;
    private final SubjectService subjectService;
    private final TermService termService;
    private final UserService userService;
    private final TeachingService teachingService;
    private final NotificationService notificationService;
    private final NoticeService noticeService;
    private final MessageService messageService;

    @Operation(summary = "可见班级列表")
    @GetMapping("/classes")
    public Result<List<ClazzVO>> classes() {
        return Result.ok(clazzService.toVOs(visibleClasses()));
    }

    @Operation(summary = "年级列表")
    @GetMapping("/grades")
    public Result<List<String>> grades() {
        List<String> grades = visibleClasses().stream().map(Clazz::getGradeName).distinct().sorted().toList();
        return Result.ok(grades);
    }

    @Operation(summary = "启用中的科目")
    @GetMapping("/subjects")
    public Result<List<Subject>> subjects() {
        return Result.ok(subjectService.listEnabled());
    }

    @Operation(summary = "全部学期")
    @GetMapping("/terms")
    public Result<List<Term>> terms() {
        return Result.ok(termService.listAll());
    }

    @Operation(summary = "当前学期")
    @GetMapping("/current-term")
    public Result<Term> currentTerm() {
        return Result.ok(termService.current());
    }

    @Operation(summary = "顶栏角标数量：站内消息 notifications、未读通知 notices、未读留言 messages")
    @GetMapping("/badges")
    public Result<Map<String, Long>> badges() {
        LoginUser user = UserContext.get();
        Map<String, Long> map = new LinkedHashMap<>();
        map.put("notifications", notificationService.unreadCount());
        map.put("notices", noticeService.countUnreadFor(user));
        map.put("messages", user.isFamily() || user.isTeacher() ? messageService.unreadCount() : 0);
        return Result.ok(map);
    }

    @Operation(summary = "班级学生名单")
    @GetMapping("/students")
    public Result<List<UserVO>> students(@RequestParam Long classId) {
        checkClassAccess(classId);
        return Result.ok(userService.toVOs(userService.studentsOfClass(classId)));
    }

    @Operation(summary = "学生信息（含绑定的家长）")
    @GetMapping("/student-family")
    public Result<StudentFamilyVO> studentFamily(@RequestParam Long studentId) {
        User student = userService.get(studentId);
        if (!Role.STUDENT.name().equals(student.getRole())) {
            throw BusinessException.param("该用户不是学生");
        }
        checkClassAccess(student.getClassId());
        StudentFamilyVO vo = new StudentFamilyVO();
        vo.setStudent(userService.toVO(student));
        User parent = userService.parentOf(studentId);
        vo.setParent(parent == null ? null : userService.toVO(parent));
        return Result.ok(vo);
    }

    @Operation(summary = "教师列表")
    @GetMapping("/teachers")
    public Result<List<UserVO>> teachers() {
        return Result.ok(userService.toVOs(userService.listByRole(Role.TEACHER)));
    }

    @Operation(summary = "任课安排")
    @GetMapping("/teachings")
    public Result<List<TeachingVO>> teachings(@RequestParam(required = false) Long classId,
                                              @RequestParam(required = false) Long teacherId) {
        if (classId == null && teacherId == null) {
            throw BusinessException.param("classId 与 teacherId 至少提供一个");
        }
        return Result.ok(teachingService.list(classId, teacherId));
    }

    @Operation(summary = "我的任课安排（教师）")
    @GetMapping("/my-teachings")
    public Result<List<TeachingVO>> myTeachings() {
        return Result.ok(teachingService.list(null, UserContext.getUserId()));
    }

    /** 当前用户可见的班级：管理员全部；教师为班主任或任课的班级；学生/家长为本人（孩子）班级 */
    private List<Clazz> visibleClasses() {
        LoginUser user = UserContext.get();
        if (user.isAdmin()) {
            return clazzService.listAll();
        }
        if (user.isTeacher()) {
            return clazzService.listByIds(clazzService.teacherClassIds(user.userId()));
        }
        return user.classId() == null ? List.of() : clazzService.listByIds(List.of(user.classId()));
    }

    private void checkClassAccess(Long classId) {
        LoginUser user = UserContext.get();
        if (user.isAdmin()) {
            return;
        }
        if (user.isTeacher()) {
            clazzService.checkTeacherAccess(user.userId(), classId);
            return;
        }
        if (user.isFamily() && user.classId() != null && user.classId().equals(classId)) {
            return;
        }
        throw BusinessException.forbidden("无权查看该班级数据");
    }

    /** 学生及其家长 */
    @lombok.Data
    public static class StudentFamilyVO {
        private UserVO student;
        private UserVO parent;
    }
}
