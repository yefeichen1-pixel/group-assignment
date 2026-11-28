package com.hsp.modules.leave.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hsp.common.BusinessException;
import com.hsp.common.PageResult;
import com.hsp.common.enums.Role;
import com.hsp.common.util.ExcelUtil;
import com.hsp.common.util.JsonUtil;
import com.hsp.config.AppProperties;
import com.hsp.modules.leave.dto.LeaveActionRequest;
import com.hsp.modules.leave.dto.LeaveApplyRequest;
import com.hsp.modules.leave.dto.LeaveQuery;
import com.hsp.modules.leave.entity.LeaveApproval;
import com.hsp.modules.leave.entity.LeaveRequest;
import com.hsp.modules.leave.excel.LeaveExportRow;
import com.hsp.modules.leave.mapper.LeaveApprovalMapper;
import com.hsp.modules.leave.mapper.LeaveRequestMapper;
import com.hsp.modules.leave.vo.ApprovalVO;
import com.hsp.modules.leave.vo.LeaveVO;
import com.hsp.security.LoginUser;
import com.hsp.security.UserContext;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.UserMapper;
import com.hsp.system.service.AccessService;
import com.hsp.system.service.ClazzService;
import com.hsp.system.service.NotificationService;
import com.hsp.system.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 请假审批服务
 * <p>
 * 流程：学生或家长提交 → 班主任审批 → （时长超过阈值）学校审批 → 通过 / 驳回；提交人在审批完成前可撤回。
 * 学生本人发起时需家长确认知晓。每一次操作都写入 leave_approval，实现审批过程留痕。
 */
@Service
@RequiredArgsConstructor
public class LeaveService {

    public static final String STATUS_PENDING_TEACHER = "PENDING_TEACHER";
    public static final String STATUS_PENDING_SCHOOL = "PENDING_SCHOOL";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_WITHDRAWN = "WITHDRAWN";

    private static final Set<String> TYPES = Set.of("SICK", "PERSONAL", "OTHER");
    private static final Map<String, String> TYPE_TEXT = Map.of("SICK", "病假", "PERSONAL", "事假", "OTHER", "其他");
    private static final Map<String, String> STATUS_TEXT = Map.of(
            STATUS_PENDING_TEACHER, "待班主任审批",
            STATUS_PENDING_SCHOOL, "待学校审批",
            STATUS_APPROVED, "已通过",
            STATUS_REJECTED, "已驳回",
            STATUS_WITHDRAWN, "已撤回");
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final LeaveRequestMapper leaveRequestMapper;
    private final LeaveApprovalMapper leaveApprovalMapper;
    private final UserMapper userMapper;
    private final UserService userService;
    private final ClazzService clazzService;
    private final AccessService accessService;
    private final NotificationService notificationService;
    private final AppProperties props;

    // ------------------------------------------------------------------
    // 查询
    // ------------------------------------------------------------------

    /** 分页查询：学生/家长只看自己（孩子）的；教师看所带班级学生的；管理员看全部 */
    public PageResult<LeaveVO> page(LeaveQuery query) {
        List<Long> visibleStudents = visibleStudentIds(UserContext.get(), query.getKeyword());
        if (visibleStudents == null) {
            return PageResult.of(0, query.pageNo(), query.pageSize(), List.of());
        }
        Page<LeaveRequest> page = leaveRequestMapper.selectPage(query.mpPage(), buildWrapper(query, visibleStudents));
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), toVOs(page.getRecords(), false));
    }

    public LeaveVO detail(Long id) {
        LeaveRequest leave = get(id);
        LoginUser user = UserContext.get();
        if (user.isFamily()) {
            if (!user.studentId().equals(leave.getStudentId())) {
                throw BusinessException.forbidden("只能查看自己（孩子）的请假记录");
            }
        } else if (user.isTeacher()) {
            User student = userService.get(leave.getStudentId());
            if (student.getClassId() != null) {
                accessService.checkClassRead(student.getClassId());
            }
        }
        return toVOs(List.of(leave), true).get(0);
    }

    /** 按状态、类型统计当前用户可见的请假数据 */
    public Map<String, Object> stats() {
        List<Long> visibleStudents = visibleStudentIds(UserContext.get(), null);
        long pendingTeacher = 0;
        long pendingSchool = 0;
        long approved = 0;
        long rejected = 0;
        long withdrawn = 0;
        Map<String, Long> byType = new LinkedHashMap<>();
        for (String type : List.of("SICK", "PERSONAL", "OTHER")) {
            byType.put(TYPE_TEXT.get(type), 0L);
        }
        if (visibleStudents != null && !visibleStudents.isEmpty()) {
            for (Map<String, Object> row : leaveRequestMapper.selectMaps(Wrappers.<LeaveRequest>query()
                    .select("status AS status", "leave_type AS leaveType", "COUNT(*) AS cnt")
                    .in("student_id", visibleStudents)
                    .groupBy("status", "leave_type"))) {
                long cnt = ((Number) row.get("cnt")).longValue();
                switch (String.valueOf(row.get("status"))) {
                    case STATUS_PENDING_TEACHER -> pendingTeacher += cnt;
                    case STATUS_PENDING_SCHOOL -> pendingSchool += cnt;
                    case STATUS_APPROVED -> approved += cnt;
                    case STATUS_REJECTED -> rejected += cnt;
                    case STATUS_WITHDRAWN -> withdrawn += cnt;
                    default -> {
                        // 未知状态不计入
                    }
                }
                byType.merge(TYPE_TEXT.getOrDefault(String.valueOf(row.get("leaveType")), "其他"), cnt, Long::sum);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pendingTeacher", pendingTeacher);
        result.put("pendingSchool", pendingSchool);
        result.put("approved", approved);
        result.put("rejected", rejected);
        result.put("withdrawn", withdrawn);
        result.put("byType", byType);
        return result;
    }

    /** 导出请假记录（教师 / 管理员） */
    public void export(LeaveQuery query, HttpServletResponse response) throws IOException {
        if (UserContext.get().isFamily()) {
            throw BusinessException.forbidden("无权导出请假记录");
        }
        List<Long> visibleStudents = visibleStudentIds(UserContext.get(), query.getKeyword());
        List<LeaveExportRow> rows = new ArrayList<>();
        if (visibleStudents != null && !visibleStudents.isEmpty()) {
            List<LeaveRequest> list = leaveRequestMapper.selectList(
                    buildWrapper(query, visibleStudents).last("LIMIT 5000"));
            for (LeaveVO vo : toVOs(list, false)) {
                LeaveExportRow row = new LeaveExportRow();
                row.setLeaveNo(vo.getLeaveNo());
                row.setStudentName(vo.getStudentName());
                row.setClassName(vo.getClassName());
                row.setApplicantName(vo.getApplicantName());
                row.setLeaveType(vo.getLeaveTypeText());
                row.setStartTime(vo.getStartTime() == null ? null : vo.getStartTime().format(DATETIME));
                row.setEndTime(vo.getEndTime() == null ? null : vo.getEndTime().format(DATETIME));
                row.setDurationHours(vo.getDurationHours());
                row.setReason(vo.getReason());
                row.setStatus(vo.getStatusText());
                row.setCreatedTime(vo.getCreatedTime() == null ? null : vo.getCreatedTime().format(DATETIME));
                rows.add(row);
            }
        }
        ExcelUtil.export(response, "请假记录", "请假记录", LeaveExportRow.class, rows);
    }

    private LambdaQueryWrapper<LeaveRequest> buildWrapper(LeaveQuery query, List<Long> visibleStudents) {
        return Wrappers.<LeaveRequest>lambdaQuery()
                .in(!visibleStudents.isEmpty(), LeaveRequest::getStudentId, visibleStudents)
                .apply(visibleStudents.isEmpty(), "1 = 0")
                .eq(StringUtils.hasText(query.getStatus()), LeaveRequest::getStatus, query.getStatus())
                .eq(StringUtils.hasText(query.getLeaveType()), LeaveRequest::getLeaveType, query.getLeaveType())
                .ge(query.getStartDate() != null, LeaveRequest::getStartTime,
                        query.getStartDate() == null ? null : query.getStartDate().atStartOfDay())
                .le(query.getEndDate() != null, LeaveRequest::getStartTime,
                        query.getEndDate() == null ? null : query.getEndDate().atTime(23, 59, 59))
                .orderByDesc(LeaveRequest::getCreatedTime);
    }

    // ------------------------------------------------------------------
    // 申请 / 撤回 / 家长确认
    // ------------------------------------------------------------------

    @Transactional(rollbackFor = Exception.class)
    public LeaveVO apply(LeaveApplyRequest req) {
        if (!TYPES.contains(req.getLeaveType())) {
            throw BusinessException.param("请假类型不正确");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw BusinessException.param("结束时间必须晚于开始时间");
        }
        if (!req.getEndTime().isAfter(now)) {
            throw BusinessException.param("结束时间已过，无需请假");
        }
        if (req.getStartTime().isBefore(now.minusDays(7))) {
            throw BusinessException.param("开始时间不能早于 7 天前");
        }
        LoginUser user = UserContext.get();
        if (!user.isFamily()) {
            throw BusinessException.forbidden("只有学生本人或家长可以发起请假");
        }
        User student = accessService.targetStudent(null);
        if (student.getClassId() == null) {
            throw new BusinessException("当前学生未分配班级，请联系管理员");
        }
        LeaveRequest leave = new LeaveRequest();
        leave.setLeaveNo(nextLeaveNo());
        leave.setStudentId(student.getId());
        leave.setApplicantId(user.userId());
        leave.setApplicantRole(user.role().name());
        leave.setLeaveType(req.getLeaveType());
        leave.setStartTime(req.getStartTime());
        leave.setEndTime(req.getEndTime());
        leave.setDurationHours(BigDecimal.valueOf(Duration.between(req.getStartTime(), req.getEndTime()).toMinutes())
                .divide(BigDecimal.valueOf(60), 1, RoundingMode.HALF_UP));
        leave.setReason(req.getReason().trim());
        leave.setAttachments(JsonUtil.fromAttachments(req.getAttachments()));
        leave.setStatus(STATUS_PENDING_TEACHER);
        leaveRequestMapper.insert(leave);
        record(leave.getId(), 0, user.userId(), user.role().name(), "SUBMIT", leave.getReason());

        // 通知班主任审批
        Clazz clazz = clazzService.get(student.getClassId());
        String typeText = TYPE_TEXT.get(req.getLeaveType());
        if (clazz.getHeadTeacherId() != null) {
            notificationService.push(clazz.getHeadTeacherId(), NotificationService.TYPE_LEAVE, "待审批的请假申请",
                    user.realName() + "为学生「" + student.getRealName() + "」提交了" + typeText + "申请（"
                            + durationText(leave.getDurationHours()) + "），请及时审批。",
                    "/teacher/leave/" + leave.getId(), leave.getId());
        }
        // 学生本人发起：请家长确认知晓
        if (user.isStudent()) {
            User parent = userService.parentOf(student.getId());
            if (parent != null) {
                notificationService.push(parent.getId(), NotificationService.TYPE_LEAVE, "孩子请假待确认",
                        student.getRealName() + "提交了" + typeText + "申请，请确认知晓。",
                        "/parent/leave/" + leave.getId(), leave.getId());
            }
        }
        return toVOs(List.of(leave), true).get(0);
    }

    /** 撤回：仅申请人本人，且尚在审批中 */
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(Long id) {
        LeaveRequest leave = get(id);
        LoginUser user = UserContext.get();
        if (!user.userId().equals(leave.getApplicantId())) {
            throw BusinessException.forbidden("只有申请人本人可以撤回");
        }
        if (!STATUS_PENDING_TEACHER.equals(leave.getStatus()) && !STATUS_PENDING_SCHOOL.equals(leave.getStatus())) {
            throw new BusinessException("该申请已审批完成，不能撤回");
        }
        leaveRequestMapper.update(null, Wrappers.<LeaveRequest>lambdaUpdate()
                .eq(LeaveRequest::getId, id).set(LeaveRequest::getStatus, STATUS_WITHDRAWN));
        record(id, 0, user.userId(), user.role().name(), "WITHDRAW", "申请人撤回申请");
    }

    /** 家长确认知晓（学生本人发起的请假） */
    public void ack(Long id) {
        LeaveRequest leave = get(id);
        LoginUser user = UserContext.get();
        if (!user.isParent() || user.studentId() == null || !user.studentId().equals(leave.getStudentId())) {
            throw BusinessException.forbidden("只有该学生的家长可以确认");
        }
        if (leave.getParentAckTime() != null) {
            return;
        }
        leaveRequestMapper.update(null, Wrappers.<LeaveRequest>lambdaUpdate()
                .eq(LeaveRequest::getId, id).set(LeaveRequest::getParentAckTime, LocalDateTime.now()));
    }

    // ------------------------------------------------------------------
    // 审批
    // ------------------------------------------------------------------

    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, LeaveActionRequest req) {
        decide(id, req, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, LeaveActionRequest req) {
        decide(id, req, false);
    }

    private void decide(Long id, LeaveActionRequest req, boolean agree) {
        LeaveRequest leave = get(id);
        String comment = StringUtils.hasText(req.getComment()) ? req.getComment().trim() : null;
        if (!agree && comment == null) {
            throw BusinessException.param("驳回时请填写审批意见");
        }
        LoginUser user = UserContext.get();
        LocalDateTime now = LocalDateTime.now();
        boolean atTeacherStep = STATUS_PENDING_TEACHER.equals(leave.getStatus());
        boolean atSchoolStep = STATUS_PENDING_SCHOOL.equals(leave.getStatus());
        if (!atTeacherStep && !atSchoolStep) {
            throw new BusinessException("该申请已处理，请刷新后查看");
        }
        User student = userService.get(leave.getStudentId());
        int step;
        if (atTeacherStep) {
            step = 1;
            if (user.isTeacher()
                    && (student.getClassId() == null || !clazzService.isHeadTeacher(user.userId(), student.getClassId()))) {
                throw BusinessException.forbidden("只有学生所在班级的班主任可以审批");
            }
        } else {
            step = 2;
            if (!user.isAdmin()) {
                throw BusinessException.forbidden("该请假申请需要由学校（教务处）审批");
            }
        }
        String approverRole = user.role().name();
        String typeText = TYPE_TEXT.getOrDefault(leave.getLeaveType(), "其他");

        // 驳回：流程结束
        if (!agree) {
            leaveRequestMapper.update(null, Wrappers.<LeaveRequest>lambdaUpdate()
                    .eq(LeaveRequest::getId, id)
                    .set(LeaveRequest::getStatus, STATUS_REJECTED)
                    .set(LeaveRequest::getFinishedTime, now));
            record(id, step, user.userId(), approverRole, "REJECT", comment);
            notificationService.pushTo(userService.familyOf(student.getId()), NotificationService.TYPE_LEAVE,
                    "请假申请未通过", student.getRealName() + "的" + typeText + "申请被驳回。意见：" + comment,
                    "/{r}/leave/" + id, id);
            return;
        }
        // 班主任同意，但时长超过阈值：转学校审批
        boolean needSchool = leave.getDurationHours() != null
                && leave.getDurationHours().compareTo(BigDecimal.valueOf(props.getLeaveSchoolThresholdHours())) > 0;
        if (atTeacherStep && needSchool) {
            leaveRequestMapper.update(null, Wrappers.<LeaveRequest>lambdaUpdate()
                    .eq(LeaveRequest::getId, id).set(LeaveRequest::getStatus, STATUS_PENDING_SCHOOL));
            record(id, step, user.userId(), approverRole, "APPROVE", comment);
            for (User admin : userService.listByRole(Role.ADMIN)) {
                notificationService.push(admin.getId(), NotificationService.TYPE_LEAVE, "长期请假待学校审批",
                        "学生「" + student.getRealName() + "」的" + typeText + "申请（"
                                + durationText(leave.getDurationHours()) + "）已由班主任同意，请学校审批。",
                        "/admin/leave/" + id, id);
            }
            return;
        }
        // 通过
        leaveRequestMapper.update(null, Wrappers.<LeaveRequest>lambdaUpdate()
                .eq(LeaveRequest::getId, id)
                .set(LeaveRequest::getStatus, STATUS_APPROVED)
                .set(LeaveRequest::getFinishedTime, now));
        record(id, step, user.userId(), approverRole, "APPROVE", comment);
        notificationService.pushTo(userService.familyOf(student.getId()), NotificationService.TYPE_LEAVE,
                "请假申请已通过",
                student.getRealName() + "的" + typeText + "申请已通过" + (comment == null ? "。" : "，意见：" + comment),
                "/{r}/leave/" + id, id);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /**
     * 当前用户可见的学生ID集合。
     *
     * @return null 表示没有任何可见范围；集合为空表示没有匹配的学生
     */
    private List<Long> visibleStudentIds(LoginUser user, String keyword) {
        List<User> students;
        if (user.isFamily()) {
            students = user.studentId() == null ? List.of() : List.of(userService.get(user.studentId()));
        } else if (user.isTeacher()) {
            List<Long> classIds = clazzService.teacherClassIds(user.userId());
            if (classIds.isEmpty()) {
                return null;
            }
            students = userMapper.selectList(Wrappers.<User>lambdaQuery()
                    .eq(User::getRole, Role.STUDENT.name()).in(User::getClassId, classIds));
        } else {
            students = userMapper.selectList(Wrappers.<User>lambdaQuery().eq(User::getRole, Role.STUDENT.name()));
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            students = students.stream()
                    .filter(s -> s.getRealName().contains(kw) || String.valueOf(s.getStudentNo()).contains(kw))
                    .toList();
        }
        return students.stream().map(User::getId).toList();
    }

    private void record(Long leaveId, int step, Long approverId, String approverRole, String action, String comment) {
        LeaveApproval approval = new LeaveApproval();
        approval.setLeaveId(leaveId);
        approval.setStep(step);
        approval.setApproverId(approverId);
        approval.setApproverRole(approverRole);
        approval.setAction(action);
        approval.setComment(comment);
        approval.setApproveTime(LocalDateTime.now());
        leaveApprovalMapper.insert(approval);
    }

    private LeaveRequest get(Long id) {
        LeaveRequest leave = id == null ? null : leaveRequestMapper.selectById(id);
        if (leave == null) {
            throw BusinessException.notFound("请假申请不存在");
        }
        return leave;
    }

    /** 生成请假单号：QJ + 日期 + 4 位流水号 */
    private String nextLeaveNo() {
        String prefix = "QJ" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Long count = leaveRequestMapper.selectCount(
                Wrappers.<LeaveRequest>lambdaQuery().likeRight(LeaveRequest::getLeaveNo, prefix));
        int seq = (count == null ? 0 : count.intValue()) + 1;
        String leaveNo;
        do {
            leaveNo = String.format("%s%04d", prefix, seq++);
        } while (leaveRequestMapper.exists(
                Wrappers.<LeaveRequest>lambdaQuery().eq(LeaveRequest::getLeaveNo, leaveNo)));
        return leaveNo;
    }

    /** 时长文字：34.0 → 1天10小时；5.5 → 5.5小时 */
    public static String durationText(BigDecimal hours) {
        if (hours == null) {
            return "";
        }
        int days = hours.intValue() / 24;
        BigDecimal rest = hours.remainder(BigDecimal.valueOf(24)).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros();
        if (days == 0) {
            return rest.toPlainString() + "小时";
        }
        return rest.signum() == 0 ? days + "天" : days + "天" + rest.toPlainString() + "小时";
    }

    private List<LeaveVO> toVOs(List<LeaveRequest> list, boolean withApprovals) {
        List<LeaveVO> result = new ArrayList<>();
        if (list == null || list.isEmpty()) {
            return result;
        }
        Set<Long> userIds = new HashSet<>();
        list.forEach(l -> {
            userIds.add(l.getStudentId());
            userIds.add(l.getApplicantId());
        });
        Map<Long, User> users = userService.mapByIds(userIds);
        Map<Long, Clazz> classes = clazzService.mapByIds(list.stream()
                .map(l -> users.get(l.getStudentId()))
                .filter(Objects::nonNull).map(User::getClassId).filter(Objects::nonNull).toList());
        for (LeaveRequest l : list) {
            LeaveVO vo = new LeaveVO();
            vo.setId(l.getId());
            vo.setLeaveNo(l.getLeaveNo());
            vo.setStudentId(l.getStudentId());
            User student = users.get(l.getStudentId());
            vo.setStudentNo(student == null ? null : student.getStudentNo());
            vo.setStudentName(student == null ? null : student.getRealName());
            vo.setClassId(student == null ? null : student.getClassId());
            Clazz clazz = student == null ? null : classes.get(student.getClassId());
            vo.setClassName(clazz == null ? null : clazz.getClassName());
            vo.setApplicantId(l.getApplicantId());
            User applicant = users.get(l.getApplicantId());
            vo.setApplicantName(applicant == null ? null : applicant.getRealName());
            vo.setApplicantRole(l.getApplicantRole());
            vo.setLeaveType(l.getLeaveType());
            vo.setLeaveTypeText(TYPE_TEXT.getOrDefault(l.getLeaveType(), "其他"));
            vo.setStartTime(l.getStartTime());
            vo.setEndTime(l.getEndTime());
            vo.setDurationHours(l.getDurationHours());
            vo.setDurationText(durationText(l.getDurationHours()));
            vo.setReason(l.getReason());
            vo.setAttachments(JsonUtil.toAttachments(l.getAttachments()));
            vo.setStatus(l.getStatus());
            vo.setStatusText(STATUS_TEXT.getOrDefault(l.getStatus(), l.getStatus()));
            vo.setNeedParentAck("STUDENT".equals(l.getApplicantRole()) && l.getParentAckTime() == null
                    && !STATUS_WITHDRAWN.equals(l.getStatus()) && !STATUS_REJECTED.equals(l.getStatus()));
            vo.setParentAckTime(l.getParentAckTime());
            vo.setFinishedTime(l.getFinishedTime());
            vo.setCreatedTime(l.getCreatedTime());
            if (withApprovals) {
                vo.setApprovals(approvalVOs(l.getId()));
            }
            result.add(vo);
        }
        return result;
    }

    private List<ApprovalVO> approvalVOs(Long leaveId) {
        List<LeaveApproval> records = leaveApprovalMapper.selectList(Wrappers.<LeaveApproval>lambdaQuery()
                .eq(LeaveApproval::getLeaveId, leaveId).orderByAsc(LeaveApproval::getId));
        Map<Long, User> approvers = userService.mapByIds(records.stream()
                .map(LeaveApproval::getApproverId).filter(Objects::nonNull).toList());
        List<ApprovalVO> list = new ArrayList<>();
        for (LeaveApproval a : records) {
            ApprovalVO vo = new ApprovalVO();
            vo.setId(a.getId());
            vo.setStep(a.getStep());
            vo.setApproverId(a.getApproverId());
            User approver = approvers.get(a.getApproverId());
            vo.setApproverName(approver == null ? null : approver.getRealName());
            vo.setApproverRole(a.getApproverRole());
            vo.setAction(a.getAction());
            vo.setComment(a.getComment());
            vo.setApproveTime(a.getApproveTime());
            list.add(vo);
        }
        return list;
    }
}
