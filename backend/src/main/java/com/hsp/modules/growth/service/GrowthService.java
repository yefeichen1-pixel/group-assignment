package com.hsp.modules.growth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hsp.common.BusinessException;
import com.hsp.common.PageResult;
import com.hsp.common.util.JsonUtil;
import com.hsp.modules.growth.dto.GrowthQuery;
import com.hsp.modules.growth.dto.GrowthRecordSaveRequest;
import com.hsp.modules.growth.dto.TermCommentSaveRequest;
import com.hsp.modules.growth.entity.GrowthRecord;
import com.hsp.modules.growth.entity.TermComment;
import com.hsp.modules.growth.mapper.GrowthRecordMapper;
import com.hsp.modules.growth.mapper.TermCommentMapper;
import com.hsp.modules.growth.vo.GrowthOverviewVO;
import com.hsp.modules.growth.vo.GrowthRecordVO;
import com.hsp.modules.growth.vo.TermCommentVO;
import com.hsp.modules.score.vo.BucketVO;
import com.hsp.security.LoginUser;
import com.hsp.security.UserContext;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.Term;
import com.hsp.system.entity.User;
import com.hsp.system.service.AccessService;
import com.hsp.system.service.ClazzService;
import com.hsp.system.service.NotificationService;
import com.hsp.system.service.TermService;
import com.hsp.system.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 成长档案服务
 * <p>
 * 教师记录学生在思想品德、学业水平、身心健康、艺术素养、社会实践、获奖荣誉六个维度的表现；
 * 班主任撰写学期评语，发布后家长与学生可见。所有记录长期留存，形成学生的成长轨迹。
 */
@Service
@RequiredArgsConstructor
public class GrowthService {

    /** 成长档案维度（参考综合素质评价） */
    public static final List<String> CATEGORIES = List.of("MORAL", "ACADEMIC", "HEALTH", "ART", "PRACTICE", "HONOR");
    public static final Map<String, String> CATEGORY_TEXT = Map.of(
            "MORAL", "思想品德",
            "ACADEMIC", "学业水平",
            "HEALTH", "身心健康",
            "ART", "艺术素养",
            "PRACTICE", "社会实践",
            "HONOR", "获奖荣誉");
    public static final String COMMENT_DRAFT = "DRAFT";
    public static final String COMMENT_PUBLISHED = "PUBLISHED";

    private final GrowthRecordMapper growthRecordMapper;
    private final TermCommentMapper termCommentMapper;
    private final UserService userService;
    private final ClazzService clazzService;
    private final TermService termService;
    private final AccessService accessService;
    private final NotificationService notificationService;

    /** 维度字典 */
    public List<Map<String, String>> categories() {
        return CATEGORIES.stream().map(c -> Map.of("value", c, "label", CATEGORY_TEXT.get(c))).toList();
    }

    // ------------------------------------------------------------------
    // 成长记录
    // ------------------------------------------------------------------

    /** 成长记录分页：学生/家长看自己的；教师看所带班级学生的；管理员可看全部或指定学生 */
    public PageResult<GrowthRecordVO> pageRecords(GrowthQuery query) {
        LoginUser user = UserContext.get();
        Long studentId = null;
        List<Long> classIds = null;
        if (user.isFamily()) {
            studentId = user.studentId();
        } else if (query.getStudentId() != null) {
            studentId = accessService.targetStudent(query.getStudentId()).getId();
        } else if (query.getClassId() != null) {
            accessService.checkClassRead(query.getClassId());
            classIds = List.of(query.getClassId());
        } else if (user.isTeacher()) {
            classIds = clazzService.teacherClassIds(user.userId());
        }
        boolean noScope = (user.isFamily() && studentId == null) || (classIds != null && classIds.isEmpty());
        LambdaQueryWrapper<GrowthRecord> wrapper = Wrappers.<GrowthRecord>lambdaQuery()
                .apply(noScope, "1 = 0")
                .eq(studentId != null, GrowthRecord::getStudentId, studentId)
                .in(classIds != null && !classIds.isEmpty(), GrowthRecord::getClassId, classIds)
                .eq(StringUtils.hasText(query.getCategory()) && !"ALL".equals(query.getCategory()),
                        GrowthRecord::getCategory, query.getCategory())
                .eq(query.getTermId() != null, GrowthRecord::getTermId, query.getTermId())
                .like(StringUtils.hasText(query.getKeyword()), GrowthRecord::getTitle, query.getKeyword())
                .orderByDesc(GrowthRecord::getRecordDate).orderByDesc(GrowthRecord::getId);
        Page<GrowthRecord> page = growthRecordMapper.selectPage(query.mpPage(), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), toVOs(page.getRecords()));
    }

    public GrowthRecordVO recordDetail(Long id) {
        return toVOs(List.of(getRecord(id))).get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long saveRecord(GrowthRecordSaveRequest req) {
        if (!CATEGORY_TEXT.containsKey(req.getCategory())) {
            throw BusinessException.param("成长记录维度不正确");
        }
        LoginUser user = UserContext.get();
        if (!user.isAdmin() && !user.isTeacher()) {
            throw BusinessException.forbidden("只有教师可以录入成长记录");
        }
        User student = accessService.targetStudent(req.getStudentId());
        if (student.getClassId() == null) {
            throw new BusinessException("该学生未分配班级，请联系管理员");
        }
        boolean isNew = req.getId() == null;
        GrowthRecord record = isNew ? new GrowthRecord() : getRecord(req.getId());
        if (!isNew && !user.isAdmin() && !user.userId().equals(record.getRecorderId())) {
            throw BusinessException.forbidden("只能修改自己录入的记录");
        }
        record.setStudentId(student.getId());
        record.setClassId(student.getClassId());
        record.setCategory(req.getCategory());
        record.setTitle(req.getTitle().trim());
        record.setContent(req.getContent());
        record.setRecordDate(req.getRecordDate());
        record.setTermId(req.getTermId() != null ? req.getTermId() : termOf(req.getRecordDate()).getId());
        record.setAttachments(JsonUtil.fromAttachments(req.getAttachments()));
        if (record.getRecorderId() == null) {
            record.setRecorderId(user.userId());
        }
        if (isNew) {
            growthRecordMapper.insert(record);
            notificationService.pushTo(userService.familyOf(student.getId()), NotificationService.TYPE_SYSTEM,
                    "成长档案更新", user.realName() + "老师为孩子添加了成长记录：《" + record.getTitle() + "》",
                    "/{r}/growth", record.getId());
        } else {
            growthRecordMapper.updateById(record);
        }
        return record.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRecord(Long id) {
        GrowthRecord record = getRecord(id);
        LoginUser user = UserContext.get();
        if (!user.isAdmin() && !user.userId().equals(record.getRecorderId())) {
            throw BusinessException.forbidden("只能删除自己录入的记录");
        }
        growthRecordMapper.deleteById(id);
    }

    /** 成长档案总览：各维度记录数、最近记录、学期评语 */
    public GrowthOverviewVO overview(Long studentId) {
        User student = accessService.targetStudent(studentId);
        LoginUser user = UserContext.get();
        List<GrowthRecord> records = growthRecordMapper.selectList(Wrappers.<GrowthRecord>lambdaQuery()
                .eq(GrowthRecord::getStudentId, student.getId())
                .orderByDesc(GrowthRecord::getRecordDate).orderByDesc(GrowthRecord::getId));
        Map<String, Long> counts = records.stream()
                .collect(Collectors.groupingBy(GrowthRecord::getCategory, Collectors.counting()));
        GrowthOverviewVO vo = new GrowthOverviewVO();
        vo.setStudent(userService.toVO(student));
        vo.setTotalRecords((long) records.size());
        vo.setCategoryCounts(CATEGORIES.stream()
                .map(c -> new BucketVO(CATEGORY_TEXT.get(c), counts.getOrDefault(c, 0L))).toList());
        vo.setLatestRecords(toVOs(records.stream().limit(8).toList()));

        LambdaQueryWrapper<TermComment> wrapper = Wrappers.<TermComment>lambdaQuery()
                .eq(TermComment::getStudentId, student.getId());
        if (user.isFamily()) {
            wrapper.eq(TermComment::getStatus, COMMENT_PUBLISHED);
        }
        vo.setComments(toCommentVOs(termCommentMapper.selectList(wrapper.orderByDesc(TermComment::getId))));
        return vo;
    }

    // ------------------------------------------------------------------
    // 学期评语
    // ------------------------------------------------------------------

    /** 评语分页：学生/家长仅可见已发布评语 */
    public PageResult<TermCommentVO> pageComments(GrowthQuery query) {
        LoginUser user = UserContext.get();
        Long studentId = null;
        List<Long> classIds = null;
        if (user.isFamily()) {
            studentId = user.studentId();
        } else if (query.getStudentId() != null) {
            studentId = accessService.targetStudent(query.getStudentId()).getId();
        } else if (query.getClassId() != null) {
            accessService.checkClassRead(query.getClassId());
            classIds = List.of(query.getClassId());
        } else if (user.isTeacher()) {
            classIds = clazzService.teacherClassIds(user.userId());
        }
        boolean noScope = (user.isFamily() && studentId == null) || (classIds != null && classIds.isEmpty());
        LambdaQueryWrapper<TermComment> wrapper = Wrappers.<TermComment>lambdaQuery()
                .apply(noScope, "1 = 0")
                .eq(studentId != null, TermComment::getStudentId, studentId)
                .eq(query.getTermId() != null, TermComment::getTermId, query.getTermId())
                .eq(user.isFamily(), TermComment::getStatus, COMMENT_PUBLISHED)
                .orderByDesc(TermComment::getId);
        List<TermComment> all = termCommentMapper.selectList(wrapper);
        List<TermComment> list = all;
        // 按班级范围过滤（评语表未冗余班级，依据学生班级过滤）
        if (classIds != null) {
            final List<Long> scope = classIds;
            Map<Long, User> students = userService.mapByIds(all.stream().map(TermComment::getStudentId).toList());
            list = all.stream().filter(c -> {
                User stu = students.get(c.getStudentId());
                return stu != null && stu.getClassId() != null && scope.contains(stu.getClassId());
            }).toList();
        }
        int from = (int) Math.min((long) (query.pageNo() - 1) * query.pageSize(), list.size());
        int to = Math.min(from + query.pageSize(), list.size());
        return PageResult.of(list.size(), query.pageNo(), query.pageSize(),
                toCommentVOs(list.subList(from, to)));
    }

    /** 新增或修改评语：每个学生每个学期一条；班主任才能撰写 */
    @Transactional(rollbackFor = Exception.class)
    public Long saveComment(TermCommentSaveRequest req) {
        LoginUser user = UserContext.get();
        User student = accessService.targetStudent(req.getStudentId());
        checkCommentWriter(user, student);
        termService.get(req.getTermId());
        TermComment comment = req.getId() != null ? getComment(req.getId())
                : termCommentMapper.selectOne(Wrappers.<TermComment>lambdaQuery()
                        .eq(TermComment::getStudentId, student.getId())
                        .eq(TermComment::getTermId, req.getTermId()).last("LIMIT 1"));
        boolean isNew = comment == null;
        boolean wasPublished = !isNew && COMMENT_PUBLISHED.equals(comment.getStatus());
        if (isNew) {
            comment = new TermComment();
            comment.setStudentId(student.getId());
            comment.setTermId(req.getTermId());
            comment.setTeacherId(user.userId());
        }
        comment.setContent(req.getContent());
        if (Boolean.TRUE.equals(req.getPublish())) {
            comment.setStatus(COMMENT_PUBLISHED);
            if (comment.getPublishTime() == null) {
                comment.setPublishTime(LocalDateTime.now());
            }
        } else if (!wasPublished) {
            comment.setStatus(COMMENT_DRAFT);
        }
        if (isNew) {
            termCommentMapper.insert(comment);
        } else {
            termCommentMapper.updateById(comment);
        }
        if (COMMENT_PUBLISHED.equals(comment.getStatus()) && !wasPublished) {
            notifyCommentPublished(student, comment);
        }
        return comment.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void publishComment(Long id) {
        TermComment comment = getComment(id);
        LoginUser user = UserContext.get();
        User student = userService.get(comment.getStudentId());
        checkCommentWriter(user, student);
        if (!COMMENT_PUBLISHED.equals(comment.getStatus())) {
            termCommentMapper.update(null, Wrappers.<TermComment>lambdaUpdate()
                    .eq(TermComment::getId, id)
                    .set(TermComment::getStatus, COMMENT_PUBLISHED)
                    .set(TermComment::getPublishTime, LocalDateTime.now()));
            notifyCommentPublished(student, comment);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(Long id) {
        TermComment comment = getComment(id);
        LoginUser user = UserContext.get();
        if (!user.isAdmin() && !user.userId().equals(comment.getTeacherId())) {
            throw BusinessException.forbidden("只能删除自己撰写的评语");
        }
        termCommentMapper.deleteById(id);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /** 学期评语只能由学生所在班级的班主任（或管理员）撰写 */
    private void checkCommentWriter(LoginUser user, User student) {
        if (user.isAdmin()) {
            return;
        }
        if (!user.isTeacher() || student.getClassId() == null
                || !clazzService.isHeadTeacher(user.userId(), student.getClassId())) {
            throw BusinessException.forbidden("只有学生所在班级的班主任可以撰写学期评语");
        }
    }

    private void notifyCommentPublished(User student, TermComment comment) {
        Term term = termService.get(comment.getTermId());
        notificationService.pushTo(userService.familyOf(student.getId()), NotificationService.TYPE_SYSTEM,
                "学期评语发布", term.getTermName() + " 的学期评语已发布，请查看。",
                "/{r}/growth", comment.getId());
    }

    /** 记录日期所属学期，找不到时取当前学期 */
    private Term termOf(LocalDate date) {
        if (date != null) {
            for (Term term : termService.listAll()) {
                if (!date.isBefore(term.getStartDate()) && !date.isAfter(term.getEndDate())) {
                    return term;
                }
            }
        }
        return termService.current();
    }

    private GrowthRecord getRecord(Long id) {
        GrowthRecord record = id == null ? null : growthRecordMapper.selectById(id);
        if (record == null) {
            throw BusinessException.notFound("成长记录不存在");
        }
        return record;
    }

    private TermComment getComment(Long id) {
        TermComment comment = id == null ? null : termCommentMapper.selectById(id);
        if (comment == null) {
            throw BusinessException.notFound("评语不存在");
        }
        return comment;
    }

    private List<GrowthRecordVO> toVOs(List<GrowthRecord> list) {
        List<GrowthRecordVO> result = new ArrayList<>();
        if (list == null || list.isEmpty()) {
            return result;
        }
        Set<Long> userIds = new HashSet<>();
        list.forEach(r -> {
            userIds.add(r.getStudentId());
            userIds.add(r.getRecorderId());
        });
        Map<Long, User> users = userService.mapByIds(userIds);
        Map<Long, Clazz> classes = clazzService.mapByIds(list.stream().map(GrowthRecord::getClassId).toList());
        for (GrowthRecord r : list) {
            GrowthRecordVO vo = new GrowthRecordVO();
            vo.setId(r.getId());
            vo.setStudentId(r.getStudentId());
            User student = users.get(r.getStudentId());
            vo.setStudentNo(student == null ? null : student.getStudentNo());
            vo.setStudentName(student == null ? null : student.getRealName());
            vo.setClassId(r.getClassId());
            Clazz clazz = classes.get(r.getClassId());
            vo.setClassName(clazz == null ? null : clazz.getClassName());
            vo.setCategory(r.getCategory());
            vo.setCategoryName(CATEGORY_TEXT.getOrDefault(r.getCategory(), r.getCategory()));
            vo.setTitle(r.getTitle());
            vo.setContent(r.getContent());
            vo.setRecordDate(r.getRecordDate());
            vo.setTermId(r.getTermId());
            vo.setRecorderId(r.getRecorderId());
            User recorder = users.get(r.getRecorderId());
            vo.setRecorderName(recorder == null ? null : recorder.getRealName());
            vo.setAttachments(JsonUtil.toAttachments(r.getAttachments()));
            vo.setCreatedTime(r.getCreatedTime());
            result.add(vo);
        }
        return result;
    }

    private List<TermCommentVO> toCommentVOs(List<TermComment> list) {
        List<TermCommentVO> result = new ArrayList<>();
        if (list == null || list.isEmpty()) {
            return result;
        }
        Map<Long, User> users = userService.mapByIds(list.stream()
                .flatMap(c -> List.of(c.getStudentId(), c.getTeacherId()).stream()).distinct().toList());
        Map<Long, Term> terms = new HashMap<>();
        termService.listAll().forEach(t -> terms.put(t.getId(), t));
        Map<Long, Clazz> classes = clazzService.mapByIds(list.stream()
                .map(c -> users.get(c.getStudentId())).filter(Objects::nonNull).map(User::getClassId)
                .filter(Objects::nonNull).toList());
        for (TermComment c : list) {
            TermCommentVO vo = new TermCommentVO();
            vo.setId(c.getId());
            vo.setStudentId(c.getStudentId());
            User student = users.get(c.getStudentId());
            vo.setStudentNo(student == null ? null : student.getStudentNo());
            vo.setStudentName(student == null ? null : student.getRealName());
            vo.setClassId(student == null ? null : student.getClassId());
            Clazz clazz = student == null ? null : classes.get(student.getClassId());
            vo.setClassName(clazz == null ? null : clazz.getClassName());
            vo.setTermId(c.getTermId());
            Term term = terms.get(c.getTermId());
            vo.setTermName(term == null ? null : term.getTermName());
            vo.setTeacherId(c.getTeacherId());
            User teacher = users.get(c.getTeacherId());
            vo.setTeacherName(teacher == null ? null : teacher.getRealName());
            vo.setContent(c.getContent());
            vo.setStatus(c.getStatus());
            vo.setPublishTime(c.getPublishTime());
            vo.setCreatedTime(c.getCreatedTime());
            result.add(vo);
        }
        return result;
    }

    /** 供首页使用：指定学生的成长记录数 */
    public long countRecordsOf(Long studentId) {
        Long count = growthRecordMapper.selectCount(
                Wrappers.<GrowthRecord>lambdaQuery().eq(GrowthRecord::getStudentId, studentId));
        return count == null ? 0 : count;
    }

    /** 供首页使用：指定学生的各维度记录数 */
    public List<BucketVO> categoryCountsOf(Long studentId) {
        Map<String, Long> counts = new HashMap<>();
        for (Map<String, Object> row : growthRecordMapper.selectMaps(new QueryWrapper<GrowthRecord>()
                .select("category AS category", "COUNT(*) AS cnt")
                .eq("student_id", studentId)
                .groupBy("category"))) {
            counts.put(String.valueOf(row.get("category")), ((Number) row.get("cnt")).longValue());
        }
        return CATEGORIES.stream().map(c -> new BucketVO(CATEGORY_TEXT.get(c), counts.getOrDefault(c, 0L))).toList();
    }
}
