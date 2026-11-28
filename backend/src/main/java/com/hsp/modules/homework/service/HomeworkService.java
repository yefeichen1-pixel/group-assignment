package com.hsp.modules.homework.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hsp.common.BusinessException;
import com.hsp.common.PageResult;
import com.hsp.common.util.JsonUtil;
import com.hsp.modules.homework.dto.HomeworkQuery;
import com.hsp.modules.homework.dto.HomeworkReviewRequest;
import com.hsp.modules.homework.dto.HomeworkSaveRequest;
import com.hsp.modules.homework.dto.HomeworkSubmitRequest;
import com.hsp.modules.homework.entity.Homework;
import com.hsp.modules.homework.entity.HomeworkSubmission;
import com.hsp.modules.homework.mapper.HomeworkMapper;
import com.hsp.modules.homework.mapper.HomeworkSubmissionMapper;
import com.hsp.modules.homework.vo.HomeworkVO;
import com.hsp.modules.homework.vo.SubmissionVO;
import com.hsp.security.LoginUser;
import com.hsp.security.UserContext;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.Subject;
import com.hsp.system.entity.User;
import com.hsp.system.service.AccessService;
import com.hsp.system.service.ClazzService;
import com.hsp.system.service.NotificationService;
import com.hsp.system.service.SubjectService;
import com.hsp.system.service.TermService;
import com.hsp.system.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 作业推送服务
 * <p>
 * 流程：教师布置作业 → 平台通知学生与家长 → 学生在线提交 → 教师批改（等级 + 评语）→ 学生家长查看结果；
 * 家长可对未完成的孩子发起“督促”。
 * <p>
 * 状态规则：进行中(PUBLISHED) → 到达截止时间后为已截止(CLOSED)，仍可在补交期内迟交 → 超过补交期为已结束(FINISHED)。
 */
@Service
@RequiredArgsConstructor
public class HomeworkService {

    public static final String STATUS_PUBLISHED = "PUBLISHED";
    public static final String STATUS_CLOSED = "CLOSED";
    public static final String STATUS_FINISHED = "FINISHED";
    public static final String REVIEW_SUBMITTED = "SUBMITTED";
    public static final String REVIEW_REVIEWED = "REVIEWED";
    /** 截止后允许补交的时长（小时） */
    public static final int LATE_GRACE_HOURS = 72;

    private static final Set<String> TYPES = Set.of("DAILY", "WEEKEND", "HOLIDAY", "PRACTICE");
    private static final Set<String> LEVELS = Set.of("A", "B", "C", "D");
    private static final Map<String, String> LEVEL_NAMES = Map.of("A", "优", "B", "良", "C", "中", "D", "待改进");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM月dd日 HH:mm");

    private final HomeworkMapper homeworkMapper;
    private final HomeworkSubmissionMapper submissionMapper;
    private final UserService userService;
    private final ClazzService clazzService;
    private final SubjectService subjectService;
    private final TermService termService;
    private final AccessService accessService;
    private final NotificationService notificationService;

    // ------------------------------------------------------------------
    // 查询
    // ------------------------------------------------------------------

    /** 作业列表：教师看自己发布的（含提交统计），学生/家长看本班作业（含本人提交情况），管理员看全部 */
    public PageResult<HomeworkVO> page(HomeworkQuery query) {
        refreshStatus();
        LoginUser user = UserContext.get();
        LambdaQueryWrapper<Homework> wrapper = Wrappers.lambdaQuery();
        if (user.isTeacher()) {
            wrapper.eq(Homework::getTeacherId, user.userId());
        } else if (user.isFamily()) {
            wrapper.eq(Homework::getClassId, accessService.currentClassId());
        }
        wrapper.eq(query.getClassId() != null, Homework::getClassId, query.getClassId())
                .eq(query.getSubjectId() != null, Homework::getSubjectId, query.getSubjectId())
                .eq(StringUtils.hasText(query.getStatus()), Homework::getStatus, query.getStatus())
                .like(StringUtils.hasText(query.getKeyword()), Homework::getTitle, query.getKeyword())
                .orderByDesc(Homework::getPublishTime);
        Page<Homework> page = homeworkMapper.selectPage(query.mpPage(), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), toVOs(page.getRecords(), user));
    }

    public HomeworkVO detail(Long id) {
        refreshStatus();
        LoginUser user = UserContext.get();
        Homework homework = get(id);
        accessService.checkClassRead(homework.getClassId());
        return toVOs(List.of(homework), user).get(0);
    }

    /** 某次作业的全班提交情况（教师 / 管理员） */
    public Map<String, Object> submissions(Long homeworkId) {
        LoginUser user = UserContext.get();
        Homework homework = get(homeworkId);
        accessService.checkClassRead(homework.getClassId());
        Map<Long, HomeworkSubmission> byStudent = submissionMapper.selectList(
                        Wrappers.<HomeworkSubmission>lambdaQuery().eq(HomeworkSubmission::getHomeworkId, homeworkId))
                .stream().collect(Collectors.toMap(HomeworkSubmission::getStudentId, s -> s, (a, b) -> a));
        Set<Long> reviewerIds = byStudent.values().stream().map(HomeworkSubmission::getReviewerId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, User> reviewers = userService.mapByIds(reviewerIds);
        List<SubmissionVO> list = new ArrayList<>();
        for (User student : userService.studentsOfClass(homework.getClassId())) {
            HomeworkSubmission sub = byStudent.get(student.getId());
            SubmissionVO vo = sub == null ? absentVO(student, homeworkId) : toVO(sub, reviewers);
            vo.setStudentId(student.getId());
            vo.setStudentNo(student.getStudentNo());
            vo.setStudentName(student.getRealName());
            list.add(vo);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("homework", toVOs(List.of(homework), user).get(0));
        result.put("list", list);
        return result;
    }

    // ------------------------------------------------------------------
    // 教师端：布置 / 批改
    // ------------------------------------------------------------------

    @Transactional(rollbackFor = Exception.class)
    public Long save(HomeworkSaveRequest req) {
        if (StringUtils.hasText(req.getHomeworkType()) && !TYPES.contains(req.getHomeworkType())) {
            throw BusinessException.param("作业类型不正确");
        }
        if (!req.getDueTime().isAfter(LocalDateTime.now())) {
            throw BusinessException.param("截止时间必须晚于当前时间");
        }
        checkWritePermission(req.getClassId(), req.getSubjectId());
        Homework homework = req.getId() == null ? new Homework() : getOwned(req.getId());
        boolean isNew = homework.getId() == null;
        if (!isNew) {
            long submissions = submissionMapper.selectCount(
                    Wrappers.<HomeworkSubmission>lambdaQuery().eq(HomeworkSubmission::getHomeworkId, homework.getId()));
            boolean changed = !homework.getClassId().equals(req.getClassId())
                    || !homework.getSubjectId().equals(req.getSubjectId());
            if (submissions > 0 && changed) {
                throw new BusinessException("已有学生提交作业，不能再更换班级或科目");
            }
        }
        homework.setTitle(req.getTitle().trim());
        homework.setContent(req.getContent());
        homework.setHomeworkType(StringUtils.hasText(req.getHomeworkType()) ? req.getHomeworkType() : "DAILY");
        homework.setClassId(req.getClassId());
        homework.setSubjectId(req.getSubjectId());
        homework.setDueTime(req.getDueTime());
        homework.setRequireUpload(Boolean.TRUE.equals(req.getRequireUpload()) ? 1 : 0);
        homework.setAttachments(JsonUtil.fromAttachments(req.getAttachments()));
        LocalDateTime now = LocalDateTime.now();
        if (isNew) {
            homework.setTeacherId(UserContext.getUserId());
            homework.setTermId(termService.current().getId());
            homework.setPublishTime(now);
            homework.setStatus(STATUS_PUBLISHED);
            homeworkMapper.insert(homework);
            notifyNewHomework(homework);
        } else {
            // 延长截止时间后，已截止的作业恢复为进行中
            homework.setStatus(req.getDueTime().isAfter(now) ? STATUS_PUBLISHED : STATUS_CLOSED);
            homeworkMapper.update(null, Wrappers.<Homework>lambdaUpdate()
                    .eq(Homework::getId, homework.getId())
                    .set(Homework::getTitle, homework.getTitle())
                    .set(Homework::getContent, homework.getContent())
                    .set(Homework::getHomeworkType, homework.getHomeworkType())
                    .set(Homework::getClassId, homework.getClassId())
                    .set(Homework::getSubjectId, homework.getSubjectId())
                    .set(Homework::getDueTime, homework.getDueTime())
                    .set(Homework::getRequireUpload, homework.getRequireUpload())
                    .set(Homework::getAttachments, homework.getAttachments())
                    .set(Homework::getStatus, homework.getStatus()));
        }
        return homework.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Homework homework = getOwned(id);
        long submissions = submissionMapper.selectCount(
                Wrappers.<HomeworkSubmission>lambdaQuery().eq(HomeworkSubmission::getHomeworkId, id));
        if (submissions > 0) {
            throw new BusinessException("已有 " + submissions + " 名学生提交该作业，不能删除");
        }
        homeworkMapper.deleteById(id);
    }

    /** 批改：评定等级 + 评语，并通知学生与家长 */
    @Transactional(rollbackFor = Exception.class)
    public void review(Long submissionId, HomeworkReviewRequest req) {
        if (!LEVELS.contains(req.getGradeLevel())) {
            throw BusinessException.param("评定等级不正确");
        }
        HomeworkSubmission submission = submissionMapper.selectById(submissionId);
        if (submission == null) {
            throw BusinessException.notFound("提交记录不存在");
        }
        Homework homework = get(submission.getHomeworkId());
        LoginUser user = UserContext.get();
        if (user.isTeacher()) {
            boolean owner = user.userId().equals(homework.getTeacherId());
            if (!owner && !clazzService.teaches(user.userId(), homework.getClassId(), homework.getSubjectId())) {
                throw BusinessException.forbidden("只有该作业的任课教师可以批改");
            }
        }
        String comment = StringUtils.hasText(req.getTeacherComment()) ? req.getTeacherComment().trim() : null;
        submissionMapper.update(null, Wrappers.<HomeworkSubmission>lambdaUpdate()
                .eq(HomeworkSubmission::getId, submissionId)
                .set(HomeworkSubmission::getReviewStatus, REVIEW_REVIEWED)
                .set(HomeworkSubmission::getGradeLevel, req.getGradeLevel())
                .set(HomeworkSubmission::getTeacherComment, comment)
                .set(HomeworkSubmission::getReviewTime, LocalDateTime.now())
                .set(HomeworkSubmission::getReviewerId, user.userId()));
        String text = "《" + homework.getTitle() + "》已批改，等级：" + LEVEL_NAMES.get(req.getGradeLevel())
                + (comment == null ? "。" : "。评语：" + comment);
        notificationService.pushTo(userService.familyOf(submission.getStudentId()),
                NotificationService.TYPE_HOMEWORK, "作业批改结果", text,
                "/{r}/homework/" + homework.getId(), homework.getId());
    }

    // ------------------------------------------------------------------
    // 学生端：提交 / 家长端：督促
    // ------------------------------------------------------------------

    @Transactional(rollbackFor = Exception.class)
    public void submit(Long homeworkId, HomeworkSubmitRequest req) {
        Homework homework = get(homeworkId);
        LocalDateTime now = LocalDateTime.now();
        if (!Boolean.TRUE.equals(canSubmit(homework, now))) {
            throw new BusinessException("作业已结束，不能再提交");
        }
        LoginUser user = UserContext.get();
        if (!user.isStudent()) {
            throw BusinessException.forbidden("只有学生本人可以提交作业");
        }
        if (!homework.getClassId().equals(user.classId())) {
            throw BusinessException.forbidden("该作业不属于您所在班级");
        }
        boolean hasFiles = req.getAttachments() != null && !req.getAttachments().isEmpty();
        boolean hasText = StringUtils.hasText(req.getContent());
        if (!hasFiles && !hasText) {
            throw BusinessException.param("请填写作答内容或上传附件");
        }
        if (Integer.valueOf(1).equals(homework.getRequireUpload()) && !hasFiles) {
            throw BusinessException.param("该作业要求上传附件");
        }
        HomeworkSubmission submission = submissionMapper.selectOne(
                Wrappers.<HomeworkSubmission>lambdaQuery()
                        .eq(HomeworkSubmission::getHomeworkId, homeworkId)
                        .eq(HomeworkSubmission::getStudentId, user.userId())
                        .last("LIMIT 1"));
        if (submission != null && REVIEW_REVIEWED.equals(submission.getReviewStatus())) {
            throw new BusinessException("作业已被批改，不能重复提交");
        }
        boolean late = now.isAfter(homework.getDueTime());
        String content = hasText ? req.getContent().trim() : null;
        String attachments = JsonUtil.fromAttachments(req.getAttachments());
        if (submission == null) {
            submission = new HomeworkSubmission();
            submission.setHomeworkId(homeworkId);
            submission.setStudentId(user.userId());
            submission.setContent(content);
            submission.setAttachments(attachments);
            submission.setSubmitTime(now);
            submission.setIsLate(late ? 1 : 0);
            submission.setReviewStatus(REVIEW_SUBMITTED);
            submissionMapper.insert(submission);
            notificationService.push(homework.getTeacherId(), NotificationService.TYPE_HOMEWORK, "学生提交作业",
                    user.realName() + " 提交了作业《" + homework.getTitle() + "》" + (late ? "（迟交）" : ""),
                    "/teacher/homework/" + homeworkId, homeworkId);
        } else {
            submissionMapper.update(null, Wrappers.<HomeworkSubmission>lambdaUpdate()
                    .eq(HomeworkSubmission::getId, submission.getId())
                    .set(HomeworkSubmission::getContent, content)
                    .set(HomeworkSubmission::getAttachments, attachments)
                    .set(HomeworkSubmission::getSubmitTime, now)
                    .set(HomeworkSubmission::getIsLate, late ? 1 : 0));
        }
    }

    /** 家长督促：提醒尚未提交作业的孩子 */
    public void urge(Long homeworkId) {
        Homework homework = get(homeworkId);
        LoginUser user = UserContext.get();
        if (!user.isParent()) {
            throw BusinessException.forbidden("只有家长可以发起督促");
        }
        if (!homework.getClassId().equals(user.classId())) {
            throw BusinessException.forbidden("该作业不属于孩子所在班级");
        }
        HomeworkSubmission submission = submissionMapper.selectOne(
                Wrappers.<HomeworkSubmission>lambdaQuery()
                        .eq(HomeworkSubmission::getHomeworkId, homeworkId)
                        .eq(HomeworkSubmission::getStudentId, user.studentId())
                        .last("LIMIT 1"));
        if (submission != null) {
            throw new BusinessException("孩子已提交该作业，无需督促");
        }
        notificationService.push(user.studentId(), NotificationService.TYPE_HOMEWORK, "家长督促",
                user.realName() + " 督促您尽快完成作业：《" + homework.getTitle() + "》",
                "/student/homework/" + homeworkId, homeworkId);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /**
     * 根据截止时间刷新作业状态：到期 → 已截止；截止超过补交期 → 已结束。
     * 在每次查询前调用，保证状态与时间一致，无需额外的定时任务。
     */
    public void refreshStatus() {
        LocalDateTime now = LocalDateTime.now();
        homeworkMapper.update(null, Wrappers.<Homework>lambdaUpdate()
                .eq(Homework::getStatus, STATUS_PUBLISHED).lt(Homework::getDueTime, now)
                .set(Homework::getStatus, STATUS_CLOSED));
        homeworkMapper.update(null, Wrappers.<Homework>lambdaUpdate()
                .eq(Homework::getStatus, STATUS_CLOSED).lt(Homework::getDueTime, now.minusHours(LATE_GRACE_HOURS))
                .set(Homework::getStatus, STATUS_FINISHED));
    }

    private Boolean canSubmit(Homework homework, LocalDateTime now) {
        return !now.isAfter(homework.getDueTime().plusHours(LATE_GRACE_HOURS));
    }

    private void checkWritePermission(Long classId, Long subjectId) {
        LoginUser user = UserContext.get();
        if (user.isAdmin()) {
            return;
        }
        if (!user.isTeacher()) {
            throw BusinessException.forbidden("只有教师可以布置作业");
        }
        boolean allowed = clazzService.teaches(user.userId(), classId, subjectId)
                || clazzService.isHeadTeacher(user.userId(), classId);
        if (!allowed) {
            throw BusinessException.forbidden("您不是该班级的班主任或该科目的任课教师");
        }
    }

    private Homework get(Long id) {
        Homework homework = id == null ? null : homeworkMapper.selectById(id);
        if (homework == null) {
            throw BusinessException.notFound("作业不存在");
        }
        return homework;
    }

    /** 仅布置作业的教师或管理员可维护 */
    private Homework getOwned(Long id) {
        Homework homework = get(id);
        LoginUser user = UserContext.get();
        if (!user.isAdmin() && !user.userId().equals(homework.getTeacherId())) {
            throw BusinessException.forbidden("只能维护自己布置的作业");
        }
        return homework;
    }

    /** 新作业通知班级全体学生与家长 */
    private void notifyNewHomework(Homework homework) {
        List<User> users = new ArrayList<>();
        for (User student : userService.studentsOfClass(homework.getClassId())) {
            users.addAll(userService.familyOf(student.getId()));
        }
        notificationService.pushTo(users, NotificationService.TYPE_HOMEWORK, "新作业：" + homework.getTitle(),
                "截止时间：" + homework.getDueTime().format(TIME) + "，请按时完成。",
                "/{r}/homework/" + homework.getId(), homework.getId());
    }

    private List<HomeworkVO> toVOs(List<Homework> list, LoginUser user) {
        List<HomeworkVO> result = new ArrayList<>();
        if (list == null || list.isEmpty()) {
            return result;
        }
        Map<Long, User> teachers = userService.mapByIds(list.stream().map(Homework::getTeacherId).toList());
        Map<Long, Clazz> classes = clazzService.mapByIds(list.stream().map(Homework::getClassId).toList());
        Map<Long, Subject> subjects = subjectService.mapByIds(list.stream().map(Homework::getSubjectId).toList());
        List<Long> ids = list.stream().map(Homework::getId).toList();
        boolean forTeacher = !user.isFamily();
        Map<Long, Map<String, Object>> stats = forTeacher ? statsOf(ids) : Map.of();
        Map<Long, Long> classSizes = forTeacher ? clazzService.studentCounts(
                list.stream().map(Homework::getClassId).collect(Collectors.toSet())) : Map.of();
        Map<Long, HomeworkSubmission> mine = Map.of();
        if (user.isFamily()) {
            mine = submissionMapper.selectList(Wrappers.<HomeworkSubmission>lambdaQuery()
                            .eq(HomeworkSubmission::getStudentId, user.studentId())
                            .in(HomeworkSubmission::getHomeworkId, ids))
                    .stream().collect(Collectors.toMap(HomeworkSubmission::getHomeworkId, s -> s, (a, b) -> a));
        }
        Map<Long, User> reviewers = userService.mapByIds(mine.values().stream()
                .map(HomeworkSubmission::getReviewerId).filter(Objects::nonNull).toList());
        for (Homework h : list) {
            HomeworkVO vo = new HomeworkVO();
            vo.setId(h.getId());
            vo.setTitle(h.getTitle());
            vo.setContent(h.getContent());
            vo.setHomeworkType(h.getHomeworkType());
            vo.setClassId(h.getClassId());
            Clazz clazz = classes.get(h.getClassId());
            vo.setClassName(clazz == null ? null : clazz.getClassName());
            vo.setSubjectId(h.getSubjectId());
            Subject subject = subjects.get(h.getSubjectId());
            vo.setSubjectName(subject == null ? null : subject.getSubjectName());
            vo.setTeacherId(h.getTeacherId());
            User teacher = teachers.get(h.getTeacherId());
            vo.setTeacherName(teacher == null ? null : teacher.getRealName());
            vo.setTermId(h.getTermId());
            vo.setPublishTime(h.getPublishTime());
            vo.setDueTime(h.getDueTime());
            vo.setRequireUpload(Integer.valueOf(1).equals(h.getRequireUpload()));
            vo.setStatus(h.getStatus());
            vo.setAttachments(JsonUtil.toAttachments(h.getAttachments()));
            vo.setCreatedTime(h.getCreatedTime());
            if (forTeacher) {
                Map<String, Object> st = stats.getOrDefault(h.getId(), Map.of());
                long submitted = num(st.get("cnt"));
                vo.setTotalStudents(classSizes.getOrDefault(h.getClassId(), 0L));
                vo.setSubmittedCount(submitted);
                vo.setUnsubmittedCount(Math.max(0, vo.getTotalStudents() - submitted));
                vo.setLateCount(num(st.get("late")));
                vo.setReviewedCount(num(st.get("reviewed")));
                vo.setPendingReviewCount(Math.max(0, submitted - vo.getReviewedCount()));
            } else {
                HomeworkSubmission sub = mine.get(h.getId());
                vo.setMySubmission(sub == null ? null : toVO(sub, reviewers));
                vo.setMyStatus(myStatus(h, sub));
                vo.setCanSubmit(canSubmit(h, LocalDateTime.now())
                        && !REVIEW_REVIEWED.equals(sub == null ? null : sub.getReviewStatus()));
            }
            result.add(vo);
        }
        return result;
    }

    /** 各作业的提交数、迟交数、已批改数 */
    private Map<Long, Map<String, Object>> statsOf(List<Long> homeworkIds) {
        Map<Long, Map<String, Object>> map = new HashMap<>();
        for (Map<String, Object> row : submissionMapper.selectMaps(new QueryWrapper<HomeworkSubmission>()
                .select("homework_id AS homeworkId", "COUNT(*) AS cnt",
                        "IFNULL(SUM(is_late), 0) AS late", "IFNULL(SUM(review_status = 'REVIEWED'), 0) AS reviewed")
                .in("homework_id", homeworkIds)
                .groupBy("homework_id"))) {
            Object id = row.get("homeworkId");
            if (id != null) {
                map.put(((Number) id).longValue(), row);
            }
        }
        return map;
    }

    private long num(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private String myStatus(Homework homework, HomeworkSubmission submission) {
        if (submission == null) {
            return LocalDateTime.now().isAfter(homework.getDueTime()) ? "OVERDUE" : "NOT_SUBMITTED";
        }
        if (REVIEW_REVIEWED.equals(submission.getReviewStatus())) {
            return "REVIEWED";
        }
        return Integer.valueOf(1).equals(submission.getIsLate()) ? "LATE" : "SUBMITTED";
    }

    private SubmissionVO toVO(HomeworkSubmission s, Map<Long, User> reviewers) {
        SubmissionVO vo = new SubmissionVO();
        User reviewer = reviewers.get(s.getReviewerId());
        vo.setId(s.getId());
        vo.setHomeworkId(s.getHomeworkId());
        vo.setStudentId(s.getStudentId());
        vo.setContent(s.getContent());
        vo.setAttachments(JsonUtil.toAttachments(s.getAttachments()));
        vo.setSubmitTime(s.getSubmitTime());
        vo.setIsLate(Integer.valueOf(1).equals(s.getIsLate()));
        vo.setReviewStatus(s.getReviewStatus());
        vo.setGradeLevel(s.getGradeLevel());
        vo.setTeacherComment(s.getTeacherComment());
        vo.setReviewTime(s.getReviewTime());
        vo.setReviewerId(s.getReviewerId());
        vo.setReviewerName(reviewer == null ? null : reviewer.getRealName());
        return vo;
    }

    private SubmissionVO absentVO(User student, Long homeworkId) {
        SubmissionVO vo = new SubmissionVO();
        vo.setHomeworkId(homeworkId);
        vo.setStudentId(student.getId());
        vo.setStudentNo(student.getStudentNo());
        vo.setStudentName(student.getRealName());
        vo.setReviewStatus("ABSENT");
        return vo;
    }
}
