package com.hsp.modules.score.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hsp.common.BusinessException;
import com.hsp.common.util.RankUtil;
import com.hsp.modules.score.dto.ExamSaveRequest;
import com.hsp.modules.score.entity.Exam;
import com.hsp.modules.score.entity.Score;
import com.hsp.modules.score.entity.ScoreTotal;
import com.hsp.modules.score.mapper.ExamMapper;
import com.hsp.modules.score.mapper.ScoreMapper;
import com.hsp.modules.score.mapper.ScoreTotalMapper;
import com.hsp.modules.score.vo.ExamVO;
import com.hsp.security.LoginUser;
import com.hsp.security.UserContext;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.Term;
import com.hsp.system.entity.User;
import com.hsp.system.service.ClazzService;
import com.hsp.system.service.NotificationService;
import com.hsp.system.service.TermService;
import com.hsp.system.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 考试服务：考试维护、发布（统一计算班级/年级排名并通知家长学生）、撤销发布
 */
@Service
@RequiredArgsConstructor
public class ExamService {

    /** 录入中：教师可录入成绩，家长学生不可见 */
    public static final String STATUS_ENTRY = "ENTRY";
    /** 已发布：已计算排名，家长学生可见 */
    public static final String STATUS_PUBLISHED = "PUBLISHED";

    private static final Set<String> EXAM_TYPES = Set.of("MONTHLY", "MIDTERM", "FINAL", "MOCK", "OTHER");

    private final ExamMapper examMapper;
    private final ScoreMapper scoreMapper;
    private final ScoreTotalMapper scoreTotalMapper;
    private final TermService termService;
    private final ClazzService clazzService;
    private final UserService userService;
    private final NotificationService notificationService;

    public Exam get(Long id) {
        Exam exam = id == null ? null : examMapper.selectById(id);
        if (exam == null) {
            throw BusinessException.notFound("考试不存在");
        }
        return exam;
    }

    public ExamVO detail(Long id) {
        return toVO(get(id));
    }

    /** 考试列表。学生/家长只能看到本年级已发布的考试；教师看到所任教年级的考试；管理员全部 */
    public List<ExamVO> list(Long termId, String gradeName, String status) {
        LoginUser user = UserContext.get();
        LambdaQueryWrapper<Exam> wrapper = Wrappers.lambdaQuery();
        if (user.isFamily()) {
            Clazz clazz = clazzOf(user);
            if (clazz == null) {
                return List.of();
            }
            wrapper.eq(Exam::getGradeName, clazz.getGradeName()).eq(Exam::getStatus, STATUS_PUBLISHED);
        } else if (user.isTeacher()) {
            List<String> grades = clazzService.listByIds(clazzService.teacherClassIds(user.userId()))
                    .stream().map(Clazz::getGradeName).distinct().toList();
            if (grades.isEmpty()) {
                return List.of();
            }
            wrapper.in(Exam::getGradeName, grades);
        }
        wrapper.eq(termId != null, Exam::getTermId, termId)
                .eq(StringUtils.hasText(gradeName), Exam::getGradeName, gradeName)
                .eq(StringUtils.hasText(status), Exam::getStatus, status)
                .orderByDesc(Exam::getExamDate).orderByDesc(Exam::getId);
        Map<Long, Term> terms = new HashMap<>();
        termService.listAll().forEach(t -> terms.put(t.getId(), t));
        return examMapper.selectList(wrapper).stream().map(e -> toVO(e, terms)).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long save(ExamSaveRequest req) {
        if (!EXAM_TYPES.contains(req.getExamType())) {
            throw BusinessException.param("考试类型不正确");
        }
        termService.get(req.getTermId());
        if (clazzService.listByGrade(req.getGradeName()).isEmpty()) {
            throw BusinessException.param("年级「" + req.getGradeName() + "」下没有班级");
        }
        String name = req.getExamName().trim();
        boolean exists = examMapper.exists(Wrappers.<Exam>lambdaQuery()
                .eq(Exam::getExamName, name)
                .eq(Exam::getTermId, req.getTermId())
                .eq(Exam::getGradeName, req.getGradeName())
                .ne(req.getId() != null, Exam::getId, req.getId()));
        if (exists) {
            throw new BusinessException("该学期同年级已存在同名考试");
        }
        Exam exam = req.getId() == null ? new Exam() : get(req.getId());
        exam.setExamName(name);
        exam.setTermId(req.getTermId());
        exam.setGradeName(req.getGradeName());
        exam.setExamType(req.getExamType());
        exam.setExamDate(req.getExamDate());
        exam.setDescription(StringUtils.hasText(req.getDescription()) ? req.getDescription().trim() : null);
        if (exam.getId() == null) {
            exam.setStatus(STATUS_ENTRY);
            exam.setCreatedBy(UserContext.getUserId());
            examMapper.insert(exam);
        } else {
            examMapper.updateById(exam);
        }
        return exam.getId();
    }

    /**
     * 发布考试：计算全部单科与总分的班级排名、年级排名，之后家长与学生可见，并发送站内通知。
     */
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id) {
        Exam exam = get(id);
        if (!STATUS_ENTRY.equals(exam.getStatus())) {
            throw new BusinessException("仅「录入中」的考试可以发布");
        }
        computeRanks(id);
        examMapper.update(null, Wrappers.<Exam>lambdaUpdate()
                .eq(Exam::getId, id).set(Exam::getStatus, STATUS_PUBLISHED));

        List<User> users = new ArrayList<>();
        for (Clazz clazz : clazzService.listByGrade(exam.getGradeName())) {
            for (User student : userService.studentsOfClass(clazz.getId())) {
                users.addAll(userService.familyOf(student.getId()));
            }
        }
        notificationService.pushTo(users, NotificationService.TYPE_SCORE, "考试成绩发布",
                "「" + exam.getExamName() + "」成绩已发布，请及时查看。", "/{r}/score/" + id, id);
    }

    /** 撤销发布：回到录入中，总分统计作废；已录入的单科成绩保留 */
    @Transactional(rollbackFor = Exception.class)
    public void unpublish(Long id) {
        Exam exam = get(id);
        if (!STATUS_PUBLISHED.equals(exam.getStatus())) {
            throw new BusinessException("仅已发布的考试可以撤销发布");
        }
        scoreTotalMapper.delete(Wrappers.<ScoreTotal>lambdaQuery().eq(ScoreTotal::getExamId, id));
        examMapper.update(null, Wrappers.<Exam>lambdaUpdate()
                .eq(Exam::getId, id).set(Exam::getStatus, STATUS_ENTRY));
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        get(id);
        scoreMapper.delete(Wrappers.<Score>lambdaQuery().eq(Score::getExamId, id));
        scoreTotalMapper.delete(Wrappers.<ScoreTotal>lambdaQuery().eq(ScoreTotal::getExamId, id));
        examMapper.deleteById(id);
    }

    /**
     * 计算某次考试的全部排名：各单科的班级/年级排名，以及总分的班级/年级排名（写入 score_total）。
     * 缺考（成绩为空）的记录不参与排名。
     */
    @Transactional(rollbackFor = Exception.class)
    public void computeRanks(Long examId) {
        List<Score> scores = scoreMapper.selectList(Wrappers.<Score>lambdaQuery().eq(Score::getExamId, examId));
        Map<Long, List<Score>> bySubject = scores.stream()
                .filter(s -> s.getScore() != null)
                .collect(Collectors.groupingBy(Score::getSubjectId));
        for (List<Score> subjectScores : bySubject.values()) {
            Map<Long, Integer> gradeRank = RankUtil.rank(toValueMap(subjectScores));
            Map<Long, List<Score>> byClass = subjectScores.stream().collect(Collectors.groupingBy(Score::getClassId));
            for (List<Score> classScores : byClass.values()) {
                Map<Long, Integer> classRank = RankUtil.rank(toValueMap(classScores));
                for (Score s : classScores) {
                    scoreMapper.update(null, Wrappers.<Score>lambdaUpdate()
                            .eq(Score::getId, s.getId())
                            .set(Score::getClassRank, classRank.get(s.getStudentId()))
                            .set(Score::getGradeRank, gradeRank.get(s.getStudentId())));
                }
            }
        }
        // 缺考记录不参与排名
        scoreMapper.update(null, Wrappers.<Score>lambdaUpdate()
                .eq(Score::getExamId, examId).isNull(Score::getScore)
                .set(Score::getClassRank, null).set(Score::getGradeRank, null));

        // 总分
        scoreTotalMapper.delete(Wrappers.<ScoreTotal>lambdaQuery().eq(ScoreTotal::getExamId, examId));
        Map<Long, ScoreTotal> totals = new LinkedHashMap<>();
        for (Score s : scores) {
            if (s.getScore() == null) {
                continue;
            }
            ScoreTotal t = totals.computeIfAbsent(s.getStudentId(), k -> {
                ScoreTotal x = new ScoreTotal();
                x.setExamId(examId);
                x.setStudentId(k);
                x.setClassId(s.getClassId());
                x.setSubjectCount(0);
                x.setTotalScore(BigDecimal.ZERO);
                return x;
            });
            t.setSubjectCount(t.getSubjectCount() + 1);
            t.setTotalScore(t.getTotalScore().add(s.getScore()));
        }
        Map<Long, Integer> gradeRank = RankUtil.rank(totals.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().getTotalScore())));
        Map<Long, List<ScoreTotal>> byClass = totals.values().stream()
                .collect(Collectors.groupingBy(ScoreTotal::getClassId));
        for (List<ScoreTotal> classTotals : byClass.values()) {
            Map<Long, Integer> classRank = RankUtil.rank(classTotals.stream()
                    .collect(Collectors.toMap(ScoreTotal::getStudentId, ScoreTotal::getTotalScore)));
            for (ScoreTotal t : classTotals) {
                t.setClassRank(classRank.get(t.getStudentId()));
                t.setGradeRank(gradeRank.get(t.getStudentId()));
                scoreTotalMapper.insert(t);
            }
        }
    }

    private Map<Long, BigDecimal> toValueMap(List<Score> list) {
        return list.stream().collect(Collectors.toMap(Score::getStudentId, Score::getScore, (a, b) -> a));
    }

    public ExamVO toVO(Exam exam) {
        return toVO(exam, Map.of());
    }

    public ExamVO toVO(Exam exam, Map<Long, Term> terms) {
        ExamVO vo = new ExamVO();
        vo.setId(exam.getId());
        vo.setExamName(exam.getExamName());
        vo.setTermId(exam.getTermId());
        Term term = terms.get(exam.getTermId());
        vo.setTermName(term == null ? (exam.getTermId() == null ? null : termService.get(exam.getTermId()).getTermName()) : term.getTermName());
        vo.setGradeName(exam.getGradeName());
        vo.setExamType(exam.getExamType());
        vo.setExamDate(exam.getExamDate());
        vo.setStatus(exam.getStatus());
        vo.setDescription(exam.getDescription());
        vo.setCreatedBy(exam.getCreatedBy());
        vo.setCreatedTime(exam.getCreatedTime());
        return vo;
    }

    private Clazz clazzOf(LoginUser user) {
        return user.classId() == null ? null : clazzService.get(user.classId());
    }
}
