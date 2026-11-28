package com.hsp.modules.dashboard;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hsp.common.enums.Role;
import com.hsp.modules.growth.service.GrowthService;
import com.hsp.modules.homework.dto.HomeworkQuery;
import com.hsp.modules.homework.entity.Homework;
import com.hsp.modules.homework.entity.HomeworkSubmission;
import com.hsp.modules.homework.mapper.HomeworkMapper;
import com.hsp.modules.homework.mapper.HomeworkSubmissionMapper;
import com.hsp.modules.homework.service.HomeworkService;
import com.hsp.modules.homework.vo.HomeworkVO;
import com.hsp.modules.leave.entity.LeaveRequest;
import com.hsp.modules.leave.mapper.LeaveRequestMapper;
import com.hsp.modules.leave.service.LeaveService;
import com.hsp.modules.message.service.MessageService;
import com.hsp.modules.notice.service.NoticeService;
import com.hsp.modules.score.entity.Exam;
import com.hsp.modules.score.entity.ScoreTotal;
import com.hsp.modules.score.mapper.ExamMapper;
import com.hsp.modules.score.mapper.ScoreTotalMapper;
import com.hsp.modules.score.service.ExamService;
import com.hsp.modules.score.service.ScoreService;
import com.hsp.modules.score.vo.BucketVO;
import com.hsp.modules.score.vo.MyExamVO;
import com.hsp.modules.score.vo.SubjectScoreVO;
import com.hsp.modules.score.vo.TrendItemVO;
import com.hsp.security.LoginUser;
import com.hsp.security.UserContext;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.SysLog;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.SysLogMapper;
import com.hsp.system.mapper.UserMapper;
import com.hsp.system.service.AccessService;
import com.hsp.system.service.ClazzService;
import com.hsp.system.service.NotificationService;
import com.hsp.system.service.TermService;
import com.hsp.system.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 首页看板服务：按角色聚合统计卡片、图表数据与待办事项
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");
    private static final Map<String, String> NOTICE_TYPE_TEXT = Map.of(
            "SCHOOL", "学校公告", "GRADE", "年级通知", "CLASS", "班级通知", "ACTIVITY", "活动通知", "URGENT", "紧急通知");

    private final UserService userService;
    private final ClazzService clazzService;
    private final TermService termService;
    private final NotificationService notificationService;
    private final NoticeService noticeService;
    private final ScoreService scoreService;
    private final HomeworkService homeworkService;
    private final LeaveService leaveService;
    private final GrowthService growthService;
    private final MessageService messageService;
    private final AccessService accessService;
    private final UserMapper userMapper;
    private final ExamMapper examMapper;
    private final ScoreTotalMapper scoreTotalMapper;
    private final HomeworkMapper homeworkMapper;
    private final HomeworkSubmissionMapper submissionMapper;
    private final LeaveRequestMapper leaveRequestMapper;
    private final SysLogMapper sysLogMapper;

    /** 首页数据，结构随当前登录角色变化 */
    public Map<String, Object> dashboard() {
        LoginUser user = UserContext.get();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", userService.toVO(userService.get(user.userId())));
        Map<String, Object> badge = new LinkedHashMap<>();
        badge.put("notifications", notificationService.unreadCount());
        badge.put("notices", noticeService.countUnreadFor(user));
        badge.put("messages", user.isFamily() || user.isTeacher() ? messageService.unreadCount() : 0);
        data.put("badge", badge);
        data.put("currentTerm", termService.current().getTermName());
        data.put("serverTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        if (user.isAdmin()) {
            adminDashboard(data);
        } else if (user.isTeacher()) {
            teacherDashboard(data, user);
        } else {
            familyDashboard(data, user);
        }
        return data;
    }

    // ------------------------------------------------------------------
    // 学校管理员
    // ------------------------------------------------------------------

    private void adminDashboard(Map<String, Object> data) {
        Map<String, Object> cards = new LinkedHashMap<>();
        cards.put("teachers", countRole(Role.TEACHER));
        cards.put("students", countRole(Role.STUDENT));
        cards.put("parents", countRole(Role.PARENT));
        cards.put("classes", clazzService.listAll().size());
        Map<String, Long> noticeTypes = noticeService.countByType();
        cards.put("notices", noticeTypes.values().stream().mapToLong(Long::longValue).sum());
        Map<String, Object> leaveStats = leaveService.stats();
        cards.put("pendingLeaveTeacher", leaveStats.get("pendingTeacher"));
        cards.put("pendingLeaveSchool", leaveStats.get("pendingSchool"));
        long pendingReviews = submissionMapper.selectCount(Wrappers.<HomeworkSubmission>lambdaQuery()
                .eq(HomeworkSubmission::getReviewStatus, HomeworkService.REVIEW_SUBMITTED));
        cards.put("pendingReviews", pendingReviews);
        data.put("cards", cards);

        Map<String, Object> charts = new LinkedHashMap<>();
        // 各班学生数
        List<Clazz> classes = clazzService.listAll();
        Map<Long, Long> sizes = clazzService.studentCounts(classes.stream().map(Clazz::getId).toList());
        charts.put("classStudents", named(classes.stream().map(Clazz::getClassName).toList(),
                classes.stream().map(c -> sizes.getOrDefault(c.getId(), 0L)).toList()));
        // 最近一次已发布考试：各班平均总分
        Exam latest = latestPublishedExam(null);
        if (latest != null) {
            List<Clazz> gradeClasses = clazzService.listByGrade(latest.getGradeName());
            Map<Long, List<ScoreTotal>> byClass = totalsOf(latest.getId()).stream()
                    .collect(Collectors.groupingBy(ScoreTotal::getClassId));
            charts.put("classAvgTotal", Map.of(
                    "examName", latest.getExamName() + "（" + latest.getGradeName() + "）",
                    "names", gradeClasses.stream().map(Clazz::getClassName).toList(),
                    "values", gradeClasses.stream().map(c -> avgTotal(byClass.get(c.getId()))).toList()));
        }
        // 通知类型分布
        List<Map<String, Object>> noticePie = new ArrayList<>();
        NOTICE_TYPE_TEXT.forEach((type, label) -> {
            if (noticeTypes.getOrDefault(type, 0L) > 0) {
                noticePie.add(pie(label, noticeTypes.get(type)));
            }
        });
        charts.put("noticeTypes", noticePie);
        // 请假类型分布
        charts.put("leaveTypes", toPie(leaveStats.get("byType")));
        // 近 7 天登录次数
        Map<String, Long> loginByDay = new HashMap<>();
        for (Map<String, Object> row : sysLogMapper.selectMaps(new QueryWrapper<SysLog>()
                .select("DATE(created_time) AS d", "COUNT(*) AS cnt")
                .eq("module", "登录管理").eq("result", "SUCCESS")
                .ge("created_time", LocalDate.now().minusDays(6).atStartOfDay())
                .groupBy("DATE(created_time)"))) {
            Object d = row.get("d");
            if (d != null) {
                loginByDay.put(String.valueOf(d), ((Number) row.get("cnt")).longValue());
            }
        }
        List<String> days = new ArrayList<>();
        List<Long> loginCounts = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            days.add(day.format(DAY));
            loginCounts.add(loginByDay.getOrDefault(day.toString(), 0L));
        }
        charts.put("logins", Map.of("names", days, "values", loginCounts));
        data.put("charts", charts);

        List<Map<String, Object>> todos = new ArrayList<>();
        todos.add(todo("待学校审批的长期请假", ((Number) leaveStats.get("pendingSchool")).longValue(), "/admin/leave?status=PENDING_SCHOOL"));
        todos.add(todo("各班待班主任审批的请假", ((Number) leaveStats.get("pendingTeacher")).longValue(), "/admin/leave?status=PENDING_TEACHER"));
        todos.add(todo("待教师批改的作业提交", pendingReviews, "/admin/dashboard"));
        data.put("todos", todos);
    }

    // ------------------------------------------------------------------
    // 教师
    // ------------------------------------------------------------------

    private void teacherDashboard(Map<String, Object> data, LoginUser user) {
        List<Long> classIds = clazzService.teacherClassIds(user.userId());
        List<Long> headClassIds = clazzService.headClassIds(user.userId());
        List<Long> studentIds = classIds.isEmpty() ? List.of() : userMapper.selectList(
                        Wrappers.<User>lambdaQuery().select(User::getId)
                                .eq(User::getRole, Role.STUDENT.name()).in(User::getClassId, classIds))
                .stream().map(User::getId).toList();
        List<Long> headStudentIds = headClassIds.isEmpty() ? List.of() : userMapper.selectList(
                        Wrappers.<User>lambdaQuery().select(User::getId)
                                .eq(User::getRole, Role.STUDENT.name()).in(User::getClassId, headClassIds))
                .stream().map(User::getId).toList();

        Map<String, Object> cards = new LinkedHashMap<>();
        cards.put("classCount", classIds.size());
        cards.put("studentCount", studentIds.size());
        cards.put("headClassCount", headClassIds.size());
        long pendingLeaves = headStudentIds.isEmpty() ? 0 : leaveRequestMapper.selectCount(
                Wrappers.<LeaveRequest>lambdaQuery()
                        .eq(LeaveRequest::getStatus, LeaveService.STATUS_PENDING_TEACHER)
                        .in(LeaveRequest::getStudentId, headStudentIds));
        cards.put("pendingLeaves", pendingLeaves);
        List<Long> myHomeworkIds = homeworkMapper.selectList(Wrappers.<Homework>lambdaQuery()
                        .select(Homework::getId).eq(Homework::getTeacherId, user.userId()))
                .stream().map(Homework::getId).toList();
        long pendingReviews = myHomeworkIds.isEmpty() ? 0 : submissionMapper.selectCount(
                Wrappers.<HomeworkSubmission>lambdaQuery()
                        .eq(HomeworkSubmission::getReviewStatus, HomeworkService.REVIEW_SUBMITTED)
                        .in(HomeworkSubmission::getHomeworkId, myHomeworkIds));
        cards.put("pendingReviews", pendingReviews);
        cards.put("unreadMessages", messageService.unreadCount());
        cards.put("unreadNotices", noticeService.countUnreadFor(user));
        data.put("cards", cards);

        Map<String, Object> charts = new LinkedHashMap<>();
        // 我任教的班级在本年级最近一次已发布考试中的平均总分（对比年级平均）
        Map<String, String> gradeOfMyClasses = new LinkedHashMap<>();
        for (Clazz c : clazzService.listByIds(classIds)) {
            gradeOfMyClasses.put(String.valueOf(c.getId()), c.getGradeName());
        }
        if (!gradeOfMyClasses.isEmpty()) {
            Exam latest = latestPublishedExam(gradeOfMyClasses.values().iterator().next());
            if (latest != null) {
                List<Clazz> gradeClasses = clazzService.listByGrade(latest.getGradeName());
                Map<Long, List<ScoreTotal>> byClass = totalsOf(latest.getId()).stream()
                        .collect(Collectors.groupingBy(ScoreTotal::getClassId));
                List<String> names = new ArrayList<>();
                List<Double> values = new ArrayList<>();
                for (Clazz c : gradeClasses) {
                    if (classIds.contains(c.getId())) {
                        names.add(c.getClassName());
                        values.add(avgTotal(byClass.get(c.getId())));
                    }
                }
                names.add("年级平均");
                values.add(avgTotal(totalsOf(latest.getId())));
                charts.put("classAvgTotal", Map.of("examName", latest.getExamName() + "（" + latest.getGradeName() + "）",
                        "names", names, "values", values));
            }
        }
        // 我布置的作业提交情况
        HomeworkQuery homeworkQuery = new HomeworkQuery();
        homeworkQuery.setPage(1);
        homeworkQuery.setSize(6);
        List<HomeworkVO> homework = homeworkService.page(homeworkQuery).getList();
        charts.put("homework", Map.of(
                "names", homework.stream().map(h -> h.getTitle().length() > 10 ? h.getTitle().substring(0, 10) + "…" : h.getTitle()).toList(),
                "submitted", homework.stream().map(h -> nullToZero(h.getSubmittedCount())).toList(),
                "unsubmitted", homework.stream().map(h -> nullToZero(h.getUnsubmittedCount())).toList()));
        // 我所带班级的请假类型分布
        charts.put("leaveTypes", toPie(leaveService.stats().get("byType")));
        data.put("charts", charts);

        List<Map<String, Object>> todos = new ArrayList<>();
        todos.add(todo("待我审批的请假", pendingLeaves, "/teacher/leave?status=PENDING_TEACHER"));
        todos.add(todo("待我批改的作业提交", pendingReviews, "/teacher/homework"));
        todos.add(todo("未读的家长留言", ((Number) cards.get("unreadMessages")).longValue(), "/teacher/message"));
        todos.add(todo("未读的通知", ((Number) cards.get("unreadNotices")).longValue(), "/teacher/notice"));
        data.put("todos", todos);
    }

    // ------------------------------------------------------------------
    // 学生 / 家长
    // ------------------------------------------------------------------

    private void familyDashboard(Map<String, Object> data, LoginUser user) {
        User student = accessService.targetStudent(null);
        Clazz clazz = student.getClassId() == null ? null : clazzService.get(student.getClassId());
        List<MyExamVO> exams = scoreService.myExams();
        MyExamVO latest = exams.isEmpty() ? null : exams.get(0);
        List<TrendItemVO> trend = scoreService.trend(null, null);

        HomeworkQuery homeworkQuery = new HomeworkQuery();
        homeworkQuery.setPage(1);
        homeworkQuery.setSize(100);
        List<HomeworkVO> homework = homeworkService.page(homeworkQuery).getList();
        long homeworkTodo = homework.stream().filter(h -> "NOT_SUBMITTED".equals(h.getMyStatus())).count();
        long homeworkOverdue = homework.stream().filter(h -> "OVERDUE".equals(h.getMyStatus())).count();
        long homeworkSubmitted = homework.stream().filter(h -> "SUBMITTED".equals(h.getMyStatus()) || "LATE".equals(h.getMyStatus())).count();
        long homeworkReviewed = homework.stream().filter(h -> "REVIEWED".equals(h.getMyStatus())).count();

        Map<String, Object> leaveStats = leaveService.stats();
        long pendingLeaves = ((Number) leaveStats.get("pendingTeacher")).longValue()
                + ((Number) leaveStats.get("pendingSchool")).longValue();
        long needAck = 0;
        if (user.isParent()) {
            needAck = leaveRequestMapper.selectCount(Wrappers.<LeaveRequest>lambdaQuery()
                    .eq(LeaveRequest::getStudentId, student.getId())
                    .eq(LeaveRequest::getApplicantRole, "STUDENT")
                    .isNull(LeaveRequest::getParentAckTime)
                    .in(LeaveRequest::getStatus, LeaveService.STATUS_PENDING_TEACHER,
                            LeaveService.STATUS_PENDING_SCHOOL, LeaveService.STATUS_APPROVED));
        }
        List<BucketVO> growth = growthService.categoryCountsOf(student.getId());

        Map<String, Object> cards = new LinkedHashMap<>();
        cards.put("studentName", student.getRealName());
        cards.put("className", clazz == null ? null : clazz.getClassName());
        cards.put("unreadNotices", noticeService.countUnreadFor(user));
        cards.put("unreadMessages", user.isParent() ? messageService.unreadCount() : 0);
        cards.put("homeworkTodo", homeworkTodo);
        cards.put("homeworkOverdue", homeworkOverdue);
        cards.put("pendingLeaves", pendingLeaves);
        cards.put("needAck", needAck);
        cards.put("growthRecords", growth.stream().mapToLong(BucketVO::getCount).sum());
        if (latest != null) {
            cards.put("latestExamName", latest.getExam().getExamName());
            cards.put("latestTotal", latest.getTotalScore());
            cards.put("latestClassRank", latest.getClassRank());
            cards.put("latestGradeRank", latest.getGradeRank());
        }
        data.put("cards", cards);
        data.put("latestExam", latest);

        Map<String, Object> charts = new LinkedHashMap<>();
        charts.put("trend", Map.of(
                "names", trend.stream().map(TrendItemVO::getExamName).toList(),
                "totals", trend.stream().map(t -> t.getTotalScore() == null ? 0 : t.getTotalScore().doubleValue()).toList(),
                "classAvg", trend.stream().map(t -> t.getClassAvgTotal() == null ? 0 : t.getClassAvgTotal().doubleValue()).toList(),
                "gradeRanks", trend.stream().map(t -> t.getGradeRank() == null ? 0 : t.getGradeRank()).toList()));
        if (latest != null) {
            List<SubjectScoreVO> subjects = latest.getSubjects();
            charts.put("subjectScores", Map.of(
                    "examName", latest.getExam().getExamName(),
                    "names", subjects.stream().map(SubjectScoreVO::getSubjectName).toList(),
                    "scores", subjects.stream().map(s -> s.getScore() == null ? 0 : s.getScore().doubleValue()).toList(),
                    "classAvg", subjects.stream().map(s -> s.getClassAvg() == null ? 0 : s.getClassAvg().doubleValue()).toList(),
                    "full", subjects.stream().map(s -> s.getFullScore() == null ? 0 : s.getFullScore().doubleValue()).toList()));
        }
        List<Map<String, Object>> growthPie = new ArrayList<>();
        for (BucketVO b : growth) {
            if (b.getCount() > 0) {
                growthPie.add(pie(b.getLabel(), b.getCount()));
            }
        }
        charts.put("growth", growthPie);
        List<Map<String, Object>> homeworkPie = new ArrayList<>();
        homeworkPie.add(pie("未提交", homeworkTodo));
        homeworkPie.add(pie("已逾期待补交", homeworkOverdue));
        homeworkPie.add(pie("已提交待批改", homeworkSubmitted));
        homeworkPie.add(pie("已批改", homeworkReviewed));
        charts.put("homeworkStatus", homeworkPie);
        charts.put("leaveTypes", toPie(leaveStats.get("byType")));
        data.put("charts", charts);

        String rolePath = user.role().name().toLowerCase();
        List<Map<String, Object>> todos = new ArrayList<>();
        todos.add(todo("待完成的作业", homeworkTodo + homeworkOverdue, "/" + rolePath + "/homework"));
        if (user.isParent()) {
            todos.add(todo("需确认知晓的请假", needAck, "/parent/leave"));
            todos.add(todo("未读的教师留言", ((Number) cards.get("unreadMessages")).longValue(), "/parent/message"));
        }
        todos.add(todo("未读的通知", ((Number) cards.get("unreadNotices")).longValue(), "/" + rolePath + "/notice"));
        data.put("todos", todos);
    }

    // ------------------------------------------------------------------
    // 工具方法
    // ------------------------------------------------------------------

    private long countRole(Role role) {
        Long count = userMapper.selectCount(Wrappers.<User>lambdaQuery().eq(User::getRole, role.name()));
        return count == null ? 0 : count;
    }

    /** 某年级（null 表示任意年级）最近一次已发布的考试 */
    private Exam latestPublishedExam(String gradeName) {
        return examMapper.selectOne(Wrappers.<Exam>lambdaQuery()
                .eq(Exam::getStatus, ExamService.STATUS_PUBLISHED)
                .eq(gradeName != null, Exam::getGradeName, gradeName)
                .orderByDesc(Exam::getExamDate).last("LIMIT 1"));
    }

    private List<ScoreTotal> totalsOf(Long examId) {
        return scoreTotalMapper.selectList(Wrappers.<ScoreTotal>lambdaQuery().eq(ScoreTotal::getExamId, examId));
    }

    /** 班级平均总分，保留 1 位小数；无数据返回 0 */
    private double avgTotal(List<ScoreTotal> totals) {
        if (totals == null || totals.isEmpty()) {
            return 0.0;
        }
        double avg = totals.stream().mapToDouble(t -> t.getTotalScore().doubleValue()).average().orElse(0);
        return BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private Map<String, Object> named(List<String> names, List<? extends Number> values) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("names", names);
        map.put("values", values);
        return map;
    }

    private Map<String, Object> pie(String name, long value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("value", value);
        return map;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> toPie(Object byType) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (byType instanceof Map<?, ?> map) {
            map.forEach((name, value) -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("name", String.valueOf(name));
                item.put("value", value instanceof Number n ? n.longValue() : 0L);
                list.add(item);
            });
        }
        return list;
    }

    private long nullToZero(Long value) {
        return value == null ? 0 : value;
    }

    private Map<String, Object> todo(String title, long count, String link) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("title", title);
        map.put("count", count);
        map.put("link", link);
        return map;
    }
}
