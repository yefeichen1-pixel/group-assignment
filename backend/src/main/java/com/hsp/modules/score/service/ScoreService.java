package com.hsp.modules.score.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hsp.common.BusinessException;
import com.hsp.common.PageResult;
import com.hsp.common.dto.PageParam;
import com.hsp.common.util.ExcelUtil;
import com.hsp.common.util.RankUtil;
import com.hsp.modules.score.dto.ScoreBatchRequest;
import com.hsp.modules.score.entity.Exam;
import com.hsp.modules.score.entity.Score;
import com.hsp.modules.score.entity.ScoreTotal;
import com.hsp.modules.score.excel.ScoreImportRow;
import com.hsp.modules.score.mapper.ExamMapper;
import com.hsp.modules.score.mapper.ScoreMapper;
import com.hsp.modules.score.mapper.ScoreTotalMapper;
import com.hsp.modules.score.vo.*;
import com.hsp.security.LoginUser;
import com.hsp.security.UserContext;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.Subject;
import com.hsp.system.entity.User;
import com.hsp.system.service.AccessService;
import com.hsp.system.service.ClazzService;
import com.hsp.system.service.SubjectService;
import com.hsp.system.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 成绩服务：录入 / 导入导出、成绩查询、趋势分析、学情报告、班级成绩分析
 */
@Service
@RequiredArgsConstructor
public class ScoreService {

    /** 及格线：满分的 60% */
    private static final BigDecimal PASS_LINE = new BigDecimal("0.6");
    /** 优秀线：满分的 85% */
    private static final BigDecimal EXCELLENT_LINE = new BigDecimal("0.85");

    private final ExamService examService;
    private final ExamMapper examMapper;
    private final ScoreMapper scoreMapper;
    private final ScoreTotalMapper scoreTotalMapper;
    private final SubjectService subjectService;
    private final ClazzService clazzService;
    private final UserService userService;
    private final AccessService accessService;

    /**
     * 一次考试的全部成绩数据：一次查库后在内存中完成各类统计，避免重复查询。
     */
    private record ExamData(Exam exam, List<Score> scores, List<ScoreTotal> totals, Map<Long, Subject> subjects) {

        List<Score> ofStudent(Long studentId) {
            return scores.stream().filter(s -> s.getStudentId().equals(studentId)).toList();
        }

        ScoreTotal totalOf(Long studentId) {
            return totals.stream().filter(t -> t.getStudentId().equals(studentId)).findFirst().orElse(null);
        }

        List<Score> ofClassSubject(Long classId, Long subjectId) {
            return scores.stream()
                    .filter(s -> s.getClassId().equals(classId) && s.getSubjectId().equals(subjectId)).toList();
        }

        List<Score> ofSubject(Long subjectId) {
            return scores.stream().filter(s -> s.getSubjectId().equals(subjectId)).toList();
        }

        List<Score> ofClass(Long classId) {
            return scores.stream().filter(s -> s.getClassId().equals(classId)).toList();
        }

        List<ScoreTotal> totalsOfClass(Long classId) {
            return totals.stream().filter(t -> t.getClassId().equals(classId)).toList();
        }
    }

    /** 统计结果：平均分、最高分、最低分、人数、及格人数、优秀人数 */
    private record Stat(double avg, BigDecimal max, BigDecimal min, int count, long pass, long excellent) {
    }

    // ------------------------------------------------------------------
    // 成绩录入（任课教师 / 管理员）
    // ------------------------------------------------------------------

    /** 成绩录入页面数据：班级全部学生 + 该科已录入的成绩 */
    public List<ScoreEntryItemVO> entry(Long examId, Long classId, Long subjectId) {
        Exam exam = examService.get(examId);
        checkEntryPermission(exam, classId, subjectId);
        Map<Long, Score> map = scoresOf(examId, classId, subjectId);
        List<ScoreEntryItemVO> result = new ArrayList<>();
        for (User student : userService.studentsOfClass(classId)) {
            Score s = map.get(student.getId());
            result.add(new ScoreEntryItemVO(student.getId(), student.getStudentNo(), student.getRealName(),
                    s == null ? null : s.getScore(), s == null ? null : s.getRemark(),
                    s == null ? null : s.getClassRank(), s == null ? null : s.getGradeRank()));
        }
        return result;
    }

    /** 批量保存成绩（新增或覆盖）。考试发布后仅管理员可更正，更正后自动重算排名。 */
    @Transactional(rollbackFor = Exception.class)
    public int saveBatch(ScoreBatchRequest req) {
        Exam exam = checkEditable(req.getExamId());
        checkEntryPermission(exam, req.getClassId(), req.getSubjectId());
        Subject subject = subjectService.get(req.getSubjectId());
        Set<Long> studentIds = userService.studentsOfClass(req.getClassId()).stream()
                .map(User::getId).collect(Collectors.toSet());
        // 先整体校验，再统一写入，避免出现部分成功
        for (ScoreBatchRequest.Item item : req.getItems()) {
            if (!studentIds.contains(item.getStudentId())) {
                throw BusinessException.param("存在不属于该班级的学生");
            }
            if (item.getScore() != null && !inRange(item.getScore(), subject.getFullScore())) {
                throw BusinessException.param("成绩必须在 0 到 " + plain(subject.getFullScore()) + " 分之间");
            }
        }
        Map<Long, Score> existing = scoresOf(exam.getId(), req.getClassId(), req.getSubjectId());
        int changed = 0;
        for (ScoreBatchRequest.Item item : req.getItems()) {
            String remark = trimToNull(item.getRemark());
            Score score = existing.get(item.getStudentId());
            if (score == null) {
                if (item.getScore() == null && remark == null) {
                    continue;   // 既无成绩也无备注，无需保存
                }
                score = new Score();
                score.setExamId(exam.getId());
                score.setStudentId(item.getStudentId());
                score.setClassId(req.getClassId());
                score.setSubjectId(req.getSubjectId());
                score.setScore(item.getScore());
                score.setRemark(remark);
                scoreMapper.insert(score);
            } else {
                // 使用 UpdateWrapper 以支持把成绩清空
                scoreMapper.update(null, Wrappers.<Score>lambdaUpdate()
                        .eq(Score::getId, score.getId())
                        .set(Score::getScore, item.getScore())
                        .set(Score::getRemark, remark));
            }
            changed++;
        }
        if (changed > 0 && ExamService.STATUS_PUBLISHED.equals(exam.getStatus())) {
            examService.computeRanks(exam.getId());
        }
        return changed;
    }

    /**
     * Excel 导入成绩。模板列：学号、姓名、成绩、备注。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importScores(Long examId, Long classId, Long subjectId, MultipartFile file) {
        Exam exam = checkEditable(examId);
        checkEntryPermission(exam, classId, subjectId);
        Subject subject = subjectService.get(subjectId);
        List<ScoreImportRow> rows = ExcelUtil.read(file, ScoreImportRow.class);
        Map<String, User> studentsByNo = userService.studentsOfClass(classId).stream()
                .collect(Collectors.toMap(User::getStudentNo, u -> u, (a, b) -> a));
        List<String> errors = new ArrayList<>();
        List<ScoreBatchRequest.Item> items = new ArrayList<>();
        int total = 0;
        for (int i = 0; i < rows.size(); i++) {
            int rowNo = i + 2;   // Excel 第 1 行为表头
            ScoreImportRow row = rows.get(i);
            String no = trimToNull(row.getStudentNo());
            if (no == null && row.getScore() == null && trimToNull(row.getRemark()) == null) {
                continue;
            }
            total++;
            User student = no == null ? null : studentsByNo.get(no);
            if (student == null) {
                errors.add("第" + rowNo + "行：学号「" + no + "」不属于该班级");
                continue;
            }
            if (row.getScore() != null && !inRange(row.getScore(), subject.getFullScore())) {
                errors.add("第" + rowNo + "行：成绩必须在 0 到 " + plain(subject.getFullScore()) + " 分之间");
                continue;
            }
            ScoreBatchRequest.Item item = new ScoreBatchRequest.Item();
            item.setStudentId(student.getId());
            item.setScore(row.getScore());
            item.setRemark(row.getRemark());
            items.add(item);
        }
        if (!items.isEmpty()) {
            ScoreBatchRequest req = new ScoreBatchRequest();
            req.setExamId(examId);
            req.setClassId(classId);
            req.setSubjectId(subjectId);
            req.setItems(items);
            saveBatch(req);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("success", items.size());
        result.put("fail", errors.size());
        result.put("errors", errors);
        return result;
    }

    /** 下载成绩录入模板（已预填该班级学生的学号、姓名） */
    public void importTemplate(Long examId, Long classId, Long subjectId, HttpServletResponse response)
            throws IOException {
        Exam exam = examService.get(examId);
        checkEntryPermission(exam, classId, subjectId);
        Subject subject = subjectService.get(subjectId);
        Map<Long, Score> map = scoresOf(examId, classId, subjectId);
        List<ScoreImportRow> rows = new ArrayList<>();
        for (User student : userService.studentsOfClass(classId)) {
            ScoreImportRow row = new ScoreImportRow();
            row.setStudentNo(student.getStudentNo());
            row.setRealName(student.getRealName());
            Score s = map.get(student.getId());
            if (s != null) {
                row.setScore(s.getScore());
                row.setRemark(s.getRemark());
            }
            rows.add(row);
        }
        ExcelUtil.export(response, exam.getExamName() + "-" + clazzService.get(classId).getClassName()
                + "-" + subject.getSubjectName() + "-成绩录入表", "成绩", ScoreImportRow.class, rows);
    }

    /** 导出某班某次考试的全科成绩 */
    public void exportClass(Long examId, Long classId, HttpServletResponse response) throws IOException {
        Exam exam = examService.get(examId);
        accessService.checkClassRead(classId);
        Clazz clazz = clazzService.get(classId);
        ExamData data = load(exam);
        List<Subject> subjects = new ArrayList<>(data.subjects().values());
        List<List<String>> head = new ArrayList<>();
        head.add(List.of("学号"));
        head.add(List.of("姓名"));
        subjects.forEach(s -> head.add(List.of(s.getSubjectName())));
        head.add(List.of("总分"));
        head.add(List.of("班级排名"));
        head.add(List.of("年级排名"));
        List<List<Object>> rows = new ArrayList<>();
        for (User student : userService.studentsOfClass(classId)) {
            ClassScoreRowVO row = toRow(student, data, subjects);
            List<Object> cells = new ArrayList<>();
            cells.add(student.getStudentNo());
            cells.add(student.getRealName());
            for (SubjectScoreVO sv : row.getSubjects()) {
                cells.add(sv.getScore() != null ? sv.getScore() : sv.getRemark());
            }
            cells.add(row.getTotalScore());
            cells.add(row.getClassRank());
            cells.add(row.getGradeRank());
            rows.add(cells);
        }
        ExcelUtil.exportDynamic(response, exam.getExamName() + "-" + clazz.getClassName() + "-成绩表", "成绩", head, rows);
    }

    // ------------------------------------------------------------------
    // 成绩查询
    // ------------------------------------------------------------------

    /** 班级成绩表（教师 / 管理员），按姓名或学号搜索，内存分页 */
    public PageResult<ClassScoreRowVO> classScores(Long examId, Long classId, String keyword, PageParam page) {
        Exam exam = requirePublished(examId);
        checkExamForClass(exam, classId);
        ExamData data = load(exam);
        List<Subject> subjects = new ArrayList<>(data.subjects().values());
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        List<User> students = userService.studentsOfClass(classId).stream()
                .filter(s -> kw == null || s.getRealName().contains(kw) || String.valueOf(s.getStudentNo()).contains(kw))
                .toList();
        int from = (int) Math.min((long) (page.pageNo() - 1) * page.pageSize(), students.size());
        int to = Math.min(from + page.pageSize(), students.size());
        List<ClassScoreRowVO> rows = students.subList(from, to).stream()
                .map(student -> toRow(student, data, subjects)).toList();
        return PageResult.of(students.size(), page.pageNo(), page.pageSize(), rows);
    }

    /** 学生 / 家长：本人（孩子）历次已发布考试的成绩 */
    public List<MyExamVO> myExams() {
        User student = accessService.targetStudent(null);
        Clazz clazz = clazzOf(student);
        List<Exam> exams = examMapper.selectList(Wrappers.<Exam>lambdaQuery()
                .eq(Exam::getStatus, ExamService.STATUS_PUBLISHED)
                .eq(Exam::getGradeName, clazz.getGradeName())
                .orderByDesc(Exam::getExamDate).orderByDesc(Exam::getId));
        List<MyExamVO> result = new ArrayList<>();
        for (Exam exam : exams) {
            result.add(buildMyExam(exam, load(exam), student));
        }
        return result;
    }

    /** 某次考试的完整成绩。学生 / 家长只能查自己（孩子），教师需有该学生所在班级权限 */
    public MyExamVO myExam(Long examId, Long studentId) {
        User student = accessService.targetStudent(studentId);
        Exam exam = requirePublished(examId);
        checkExamForStudent(exam, student);
        return buildMyExam(exam, load(exam), student);
    }

    /** 成绩趋势：历次考试的总分、排名（可选单科） */
    public List<TrendItemVO> trend(Long studentId, Long subjectId) {
        User student = accessService.targetStudent(studentId);
        Clazz clazz = clazzOf(student);
        if (subjectId != null) {
            subjectService.get(subjectId);
        }
        List<Exam> exams = examMapper.selectList(Wrappers.<Exam>lambdaQuery()
                .eq(Exam::getStatus, ExamService.STATUS_PUBLISHED)
                .eq(Exam::getGradeName, clazz.getGradeName())
                .orderByAsc(Exam::getExamDate).orderByAsc(Exam::getId));
        List<TrendItemVO> result = new ArrayList<>();
        for (Exam exam : exams) {
            List<ScoreTotal> totals = scoreTotalMapper.selectList(Wrappers.<ScoreTotal>lambdaQuery()
                    .eq(ScoreTotal::getExamId, exam.getId()));
            TrendItemVO item = new TrendItemVO();
            item.setExamId(exam.getId());
            item.setExamName(exam.getExamName());
            item.setExamDate(exam.getExamDate());
            for (ScoreTotal t : totals) {
                if (t.getStudentId().equals(student.getId())) {
                    item.setTotalScore(t.getTotalScore());
                    item.setClassRank(t.getClassRank());
                    item.setGradeRank(t.getGradeRank());
                }
            }
            item.setClassAvgTotal(avgOf(totals.stream()
                    .filter(t -> t.getClassId().equals(clazz.getId())).toList()));
            if (subjectId != null) {
                Score s = scoreMapper.selectOne(Wrappers.<Score>lambdaQuery()
                        .eq(Score::getExamId, exam.getId())
                        .eq(Score::getStudentId, student.getId())
                        .eq(Score::getSubjectId, subjectId)
                        .last("LIMIT 1"));
                if (s != null && s.getScore() != null) {
                    item.setSubjectScore(s.getScore());
                    item.setSubjectClassRank(s.getClassRank());
                    item.setSubjectGradeRank(s.getGradeRank());
                }
            }
            result.add(item);
        }
        return result;
    }

    /** 学情报告：平台依据成绩、排名及其变化自动生成的分析结论与建议 */
    public ScoreReportVO report(Long examId, Long studentId) {
        User student = accessService.targetStudent(studentId);
        Clazz clazz = clazzOf(student);
        Exam exam = requirePublished(examId);
        checkExamForStudent(exam, student);
        MyExamVO my = buildMyExam(exam, load(exam), student);

        ScoreReportVO vo = new ScoreReportVO();
        vo.setStudentId(student.getId());
        vo.setStudentNo(student.getStudentNo());
        vo.setStudentName(student.getRealName());
        vo.setClassName(clazz.getClassName());
        vo.setExamId(exam.getId());
        vo.setExamName(exam.getExamName());
        vo.setExamDate(exam.getExamDate());
        vo.setTotalScore(my.getTotalScore());
        vo.setMaxTotal(my.getMaxTotal());
        vo.setTotalRate(my.getTotalRate());
        vo.setClassRank(my.getClassRank());
        vo.setGradeRank(my.getGradeRank());
        vo.setClassSize(my.getClassSize());
        vo.setGradeSize(my.getGradeSize());
        vo.setSubjects(my.getSubjects());

        // 与上一次考试比较
        Exam prev = examMapper.selectOne(Wrappers.<Exam>lambdaQuery()
                .eq(Exam::getStatus, ExamService.STATUS_PUBLISHED)
                .eq(Exam::getGradeName, exam.getGradeName())
                .lt(Exam::getExamDate, exam.getExamDate())
                .orderByDesc(Exam::getExamDate).last("LIMIT 1"));
        if (prev != null) {
            vo.setPreviousExamName(prev.getExamName());
            ScoreTotal prevTotal = scoreTotalMapper.selectOne(Wrappers.<ScoreTotal>lambdaQuery()
                    .eq(ScoreTotal::getExamId, prev.getId())
                    .eq(ScoreTotal::getStudentId, student.getId())
                    .last("LIMIT 1"));
            if (prevTotal != null && prevTotal.getGradeRank() != null && my.getGradeRank() != null) {
                vo.setRankChange(prevTotal.getGradeRank() - my.getGradeRank());
            }
        }
        String level = levelOf(my.getTotalRate());
        vo.setLevel(level);

        // 学科分析：按年级排名找优势学科与待提升学科
        List<SubjectScoreVO> valid = my.getSubjects().stream().filter(s -> s.getScore() != null).toList();
        List<SubjectScoreVO> strengths = valid.stream()
                .filter(s -> s.getScoreRate() >= 70)
                .sorted(Comparator.comparing(SubjectScoreVO::getGradeRank, Comparator.nullsLast(Comparator.<Integer>naturalOrder())))
                .limit(2).toList();
        List<SubjectScoreVO> weaknesses = valid.stream()
                .filter(s -> s.getScoreRate() < 70)
                .sorted(Comparator.comparing(SubjectScoreVO::getGradeRank, Comparator.nullsLast(Comparator.<Integer>reverseOrder())))
                .limit(3).toList();
        vo.setStrengths(strengths.stream()
                .map(s -> String.format("%s（年级第 %d 名）", s.getSubjectName(), s.getGradeRank())).toList());
        vo.setWeaknesses(weaknesses.stream().map(s -> {
            String text = String.format("%s（班级第 %d 名）", s.getSubjectName(), s.getClassRank());
            if (s.getClassAvg() != null) {
                BigDecimal diff = s.getClassAvg().subtract(s.getScore());
                if (diff.signum() > 0) {
                    text = String.format("%s（班级第 %d 名，低于班级平均 %s 分）", s.getSubjectName(), s.getClassRank(), plain(diff));
                }
            }
            return text;
        }).toList());

        // 文字结论
        List<String> paragraphs = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();
        String name = student.getRealName();
        if (my.getTotalScore() == null) {
            paragraphs.add(String.format("%s同学在「%s」中没有有效成绩记录（缺考或成绩尚未录入）。", name, exam.getExamName()));
            suggestions.add("请家长及时了解缺考原因，并与班主任、任课教师沟通补考安排。");
        } else {
            paragraphs.add(String.format(
                    "%s同学在「%s」中总分 %s 分（%d 门学科，满分合计 %s 分），得分率 %.1f%%，成绩等级为%s。"
                            + "班级排名第 %d 名（共 %d 人），年级排名第 %d 名（共 %d 人）。",
                    name, exam.getExamName(), plain(my.getTotalScore()), my.getSubjectCount(), plain(my.getMaxTotal()),
                    my.getTotalRate(), level, my.getClassRank(), my.getClassSize(), my.getGradeRank(), my.getGradeSize()));
            Integer change = vo.getRankChange();
            if (change == null) {
                paragraphs.add(prev == null
                        ? "本次是该年级首次发布的考试，暂无可对比的历史成绩。"
                        : "上一次考试「" + prev.getExamName() + "」中没有该学生的成绩记录，无法比较排名变化。");
            } else if (change > 0) {
                paragraphs.add(String.format("与上一次考试「%s」相比，年级排名上升了 %d 名，整体呈进步趋势，值得肯定。",
                        prev.getExamName(), change));
            } else if (change < 0) {
                paragraphs.add(String.format("与上一次考试「%s」相比，年级排名下降了 %d 名，需要引起重视。",
                        prev.getExamName(), -change));
            } else {
                paragraphs.add("与上一次考试「" + prev.getExamName() + "」相比，年级排名持平，整体保持稳定。");
            }
            if (!vo.getStrengths().isEmpty()) {
                paragraphs.add("优势学科：" + String.join("、", vo.getStrengths()) + "。");
            }
            if (!vo.getWeaknesses().isEmpty()) {
                paragraphs.add("待提升学科：" + String.join("、", vo.getWeaknesses()) + "。");
            }
            if (vo.getStrengths().isEmpty() && vo.getWeaknesses().isEmpty()) {
                paragraphs.add("各科表现较为均衡，没有明显短板，也没有特别突出的学科。");
            }
            if (weaknesses.isEmpty()) {
                suggestions.add("各科发展均衡，建议在保持的基础上适当拓展提高，可参加学科竞赛或课外拓展阅读。");
            } else {
                for (SubjectScoreVO w : weaknesses.stream().limit(2).toList()) {
                    suggestions.add("针对" + w.getSubjectName()
                            + "：建议利用课后服务时间向任课教师请教，建立错题本，每周完成一次专项巩固练习。");
                }
            }
            long absent = my.getSubjects().stream().filter(s -> Boolean.TRUE.equals(s.getAbsent())).count();
            if (absent > 0) {
                suggestions.add("存在 " + absent + " 门学科缺考，请家长及时了解原因并与任课教师沟通。");
            }
            if (change != null && change < -10) {
                suggestions.add("近期排名波动较大，请家长多关注孩子的情绪与作息，并与班主任保持沟通。");
            }
        }
        vo.setParagraphs(paragraphs);
        vo.setSuggestions(suggestions);
        return vo;
    }

    // ------------------------------------------------------------------
    // 统计分析
    // ------------------------------------------------------------------

    /** 班级成绩分析：单科统计、总分分布、等级分布、排行榜、重点关注名单 */
    public ClassAnalysisVO classAnalysis(Long examId, Long classId) {
        Exam exam = requirePublished(examId);
        checkExamForClass(exam, classId);
        Clazz clazz = clazzService.get(classId);
        ExamData data = load(exam);
        List<Subject> subjects = new ArrayList<>(data.subjects().values());
        List<Clazz> gradeClasses = clazzService.listByGrade(exam.getGradeName());
        List<Score> classScores = data.ofClass(classId);
        List<ScoreTotal> classTotals = data.totalsOfClass(classId);

        ClassAnalysisVO vo = new ClassAnalysisVO();
        vo.setExam(examService.toVO(exam));
        vo.setClassId(classId);
        vo.setClassName(clazz.getClassName());
        vo.setStudentCount(classTotals.size());
        vo.setAbsentCount(classScores.stream().filter(s -> s.getScore() == null).count());

        // 单科统计
        List<SubjectStatVO> subjectStats = new ArrayList<>();
        for (Subject subject : subjects) {
            List<Score> scores = data.ofClassSubject(classId, subject.getId());
            Stat s = stat(scores, subject.getFullScore());
            SubjectStatVO st = new SubjectStatVO();
            st.setSubjectId(subject.getId());
            st.setSubjectName(subject.getSubjectName());
            st.setFullScore(subject.getFullScore());
            st.setAvg(s.avg());
            st.setMax(s.max());
            st.setMin(s.min());
            st.setCount(s.count());
            st.setAbsentCount(scores.stream().filter(x -> x.getScore() == null).count());
            st.setPassRate(percent(s.pass(), s.count()));
            st.setExcellentRate(percent(s.excellent(), s.count()));
            st.setGradeAvg(stat(data.ofSubject(subject.getId()), subject.getFullScore()).avg());
            Map<Long, Double> classAvgs = new LinkedHashMap<>();
            for (Clazz c : gradeClasses) {
                double avg = stat(data.ofClassSubject(c.getId(), subject.getId()), subject.getFullScore()).avg();
                if (avg > 0) {
                    classAvgs.put(c.getId(), avg);
                }
            }
            st.setAvgRankInGrade(RankUtil.rank(classAvgs).get(classId));
            subjectStats.add(st);
        }
        vo.setSubjects(subjectStats);

        // 总分统计：满分取有成绩科目的满分合计
        Set<Long> scoredSubjects = classScores.stream().filter(s -> s.getScore() != null)
                .map(Score::getSubjectId).collect(Collectors.toSet());
        BigDecimal maxTotal = subjects.stream().filter(s -> scoredSubjects.contains(s.getId()))
                .map(Subject::getFullScore).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<BigDecimal> totalValues = classTotals.stream().map(ScoreTotal::getTotalScore).toList();
        StatVO totalStat = new StatVO();
        if (!totalValues.isEmpty()) {
            BigDecimal sum = totalValues.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            totalStat.setAvg(round2(sum.doubleValue() / totalValues.size()));
            totalStat.setMax(totalValues.stream().max(Comparator.naturalOrder()).orElse(null));
            totalStat.setMin(totalValues.stream().min(Comparator.naturalOrder()).orElse(null));
            totalStat.setCount(totalValues.size());
            totalStat.setFullScore(maxTotal);
        } else {
            totalStat.setAvg(0.0);
            totalStat.setCount(0);
            totalStat.setFullScore(maxTotal);
        }
        vo.setTotalStat(totalStat);

        // 总分得分率分布（每 10% 一档）
        int[] buckets = new int[10];
        for (ScoreTotal t : classTotals) {
            int idx = (int) Math.min(9, Math.floor(rate(t.getTotalScore(), maxTotal) / 10));
            buckets[idx]++;
        }
        List<BucketVO> distribution = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            distribution.add(new BucketVO((i * 10) + "%-" + ((i + 1) * 10) + "%", (long) buckets[i]));
        }
        vo.setDistribution(distribution);

        // 等级分布
        Map<String, Long> levelCounts = new LinkedHashMap<>();
        for (String label : List.of("优秀", "良好", "中等", "有待提高", "需重点关注")) {
            levelCounts.put(label, 0L);
        }
        for (ScoreTotal t : classTotals) {
            levelCounts.merge(levelOf(rate(t.getTotalScore(), maxTotal)), 1L, Long::sum);
        }
        List<BucketVO> levels = new ArrayList<>();
        levelCounts.forEach((label, count) -> levels.add(new BucketVO(label, count)));
        vo.setLevelDistribution(levels);

        // 排行榜与重点关注名单
        Map<Long, User> students = userService.mapByIds(classTotals.stream().map(ScoreTotal::getStudentId).toList());
        List<StudentTotalVO> rows = classTotals.stream()
                .map(t -> toStudentTotal(t, classScores, subjects, students, maxTotal)).toList();
        vo.setTopStudents(rows.stream()
                .sorted(Comparator.comparing(StudentTotalVO::getGradeRank, Comparator.nullsLast(Comparator.<Integer>naturalOrder())))
                .limit(10).toList());
        List<StudentTotalVO> attention = rows.stream().filter(r -> r.getReason() != null)
                .sorted(Comparator.comparing(StudentTotalVO::getTotalRate)).limit(10).toList();
        vo.setAttentionStudents(attention);

        // 本班平均总分在年级的名次
        Map<Long, Double> gradeAvg = new LinkedHashMap<>();
        for (Clazz c : gradeClasses) {
            List<ScoreTotal> totals = data.totalsOfClass(c.getId());
            if (!totals.isEmpty()) {
                gradeAvg.put(c.getId(), round2(totals.stream()
                        .mapToDouble(t -> t.getTotalScore().doubleValue()).average().orElse(0)));
            }
        }
        vo.setClassAvgRank(RankUtil.rank(gradeAvg).get(classId));
        vo.setClassCountInGrade(gradeClasses.size());
        vo.setGradeAvgTotal(avgOf(data.totals()));
        return vo;
    }

    /** 年级各班平均分对比（教师 / 管理员） */
    public List<ClassAvgVO> classCompare(Long examId) {
        Exam exam = requirePublished(examId);
        LoginUser user = UserContext.get();
        if (user.isFamily()) {
            throw BusinessException.forbidden("无权查看年级对比数据");
        }
        if (user.isTeacher()) {
            List<String> grades = clazzService.listByIds(clazzService.teacherClassIds(user.userId()))
                    .stream().map(Clazz::getGradeName).distinct().toList();
            if (!grades.contains(exam.getGradeName())) {
                throw BusinessException.forbidden("您未在该年级任教，无权查看");
            }
        }
        ExamData data = load(exam);
        List<Subject> subjects = new ArrayList<>(data.subjects().values());
        List<ClassAvgVO> list = new ArrayList<>();
        for (Clazz clazz : clazzService.listByGrade(exam.getGradeName())) {
            ClassAvgVO vo = new ClassAvgVO();
            vo.setClassId(clazz.getId());
            vo.setClassName(clazz.getClassName());
            for (Subject subject : subjects) {
                vo.getSubjectAvgs().put(subject.getSubjectName(),
                        round2(stat(data.ofClassSubject(clazz.getId(), subject.getId()), subject.getFullScore()).avg()));
            }
            vo.setAvgTotal(round2(data.totalsOfClass(clazz.getId()).stream()
                    .mapToDouble(t -> t.getTotalScore().doubleValue()).average().orElse(0)));
            list.add(vo);
        }
        Map<Long, Integer> ranks = RankUtil.rank(list.stream()
                .collect(Collectors.toMap(ClassAvgVO::getClassId, ClassAvgVO::getAvgTotal)));
        list.forEach(vo -> vo.setRank(ranks.get(vo.getClassId())));
        list.sort(Comparator.comparing(ClassAvgVO::getRank));
        return list;
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    private Exam checkEditable(Long examId) {
        Exam exam = examService.get(examId);
        if (!ExamService.STATUS_ENTRY.equals(exam.getStatus()) && !UserContext.get().isAdmin()) {
            throw new BusinessException("考试成绩已发布，不能修改；如需更正请联系学校管理员先撤销发布");
        }
        return exam;
    }

    /** 录入权限：管理员；或该班该科目的任课教师 */
    private void checkEntryPermission(Exam exam, Long classId, Long subjectId) {
        LoginUser user = UserContext.get();
        if (user.isAdmin()) {
            checkExamForClass(exam, classId);
            return;
        }
        if (!user.isTeacher()) {
            throw BusinessException.forbidden("只有任课教师可以录入成绩");
        }
        if (!clazzService.teaches(user.userId(), classId, subjectId)) {
            throw BusinessException.forbidden("您不是该班级该科目的任课教师，无法录入成绩");
        }
        checkExamForClass(exam, classId);
    }

    private void checkExamForClass(Exam exam, Long classId) {
        accessService.checkClassRead(classId);
        Clazz clazz = clazzService.get(classId);
        if (!clazz.getGradeName().equals(exam.getGradeName())) {
            throw BusinessException.param("班级「" + clazz.getClassName() + "」不属于本次考试的年级");
        }
    }

    private void checkExamForStudent(Exam exam, User student) {
        Clazz clazz = clazzOf(student);
        if (!clazz.getGradeName().equals(exam.getGradeName())) {
            throw BusinessException.param("该学生不属于本次考试的年级");
        }
    }

    private Exam requirePublished(Long examId) {
        Exam exam = examService.get(examId);
        if (!ExamService.STATUS_PUBLISHED.equals(exam.getStatus())) {
            throw new BusinessException("考试成绩尚未发布，请等待学校发布后查看");
        }
        return exam;
    }

    private Clazz clazzOf(User student) {
        if (student.getClassId() == null) {
            throw new BusinessException("该学生未分配班级，请联系管理员");
        }
        return clazzService.get(student.getClassId());
    }

    private Map<Long, Score> scoresOf(Long examId, Long classId, Long subjectId) {
        return scoreMapper.selectList(Wrappers.<Score>lambdaQuery()
                        .eq(Score::getExamId, examId).eq(Score::getClassId, classId).eq(Score::getSubjectId, subjectId))
                .stream().collect(Collectors.toMap(Score::getStudentId, s -> s, (a, b) -> a));
    }

    private ExamData load(Exam exam) {
        List<Score> scores = scoreMapper.selectList(Wrappers.<Score>lambdaQuery().eq(Score::getExamId, exam.getId()));
        List<ScoreTotal> totals = scoreTotalMapper.selectList(
                Wrappers.<ScoreTotal>lambdaQuery().eq(ScoreTotal::getExamId, exam.getId()));
        return new ExamData(exam, scores, totals,
                subjectService.mapByIds(subjectService.listEnabled().stream().map(Subject::getId).toList()));
    }

    private ClassScoreRowVO toRow(User student, ExamData data, List<Subject> subjects) {
        Map<Long, Score> mine = data.ofStudent(student.getId()).stream()
                .collect(Collectors.toMap(Score::getSubjectId, s -> s, (a, b) -> a));
        List<SubjectScoreVO> list = new ArrayList<>();
        for (Subject subject : subjects) {
            Score s = mine.get(subject.getId());
            SubjectScoreVO sv = new SubjectScoreVO();
            sv.setSubjectId(subject.getId());
            sv.setSubjectName(subject.getSubjectName());
            sv.setFullScore(subject.getFullScore());
            if (s == null) {
                sv.setAbsent(true);
                sv.setRemark("未录入");
            } else if (s.getScore() == null) {
                sv.setAbsent(true);
                sv.setRemark(StringUtils.hasText(s.getRemark()) ? s.getRemark() : "缺考");
            } else {
                sv.setScore(s.getScore());
                sv.setScoreRate(rate(s.getScore(), subject.getFullScore()));
                sv.setClassRank(s.getClassRank());
                sv.setGradeRank(s.getGradeRank());
                sv.setAbsent(false);
            }
            list.add(sv);
        }
        ClassScoreRowVO row = new ClassScoreRowVO();
        row.setStudentId(student.getId());
        row.setStudentNo(student.getStudentNo());
        row.setStudentName(student.getRealName());
        row.setSubjects(list);
        ScoreTotal t = data.totalOf(student.getId());
        if (t != null) {
            row.setTotalScore(t.getTotalScore());
            row.setClassRank(t.getClassRank());
            row.setGradeRank(t.getGradeRank());
        }
        return row;
    }

    private MyExamVO buildMyExam(Exam exam, ExamData data, User student) {
        MyExamVO vo = new MyExamVO();
        vo.setExam(examService.toVO(exam));
        List<Subject> subjects = new ArrayList<>(data.subjects().values());
        ClassScoreRowVO row = toRow(student, data, subjects);
        vo.setSubjects(row.getSubjects());
        BigDecimal maxTotal = BigDecimal.ZERO;
        int count = 0;
        for (SubjectScoreVO sv : row.getSubjects()) {
            if (sv.getScore() != null) {
                maxTotal = maxTotal.add(sv.getFullScore());
                count++;
            }
        }
        vo.setMaxTotal(maxTotal);
        vo.setSubjectCount(count);
        ScoreTotal t = data.totalOf(student.getId());
        if (t != null) {
            vo.setTotalScore(t.getTotalScore());
            vo.setClassRank(t.getClassRank());
            vo.setGradeRank(t.getGradeRank());
            vo.setTotalRate(rate(t.getTotalScore(), maxTotal));
        }
        Long classId = student.getClassId();
        vo.setClassSize((long) data.totalsOfClass(classId).size());
        vo.setGradeSize((long) data.totals().size());
        vo.setClassAvgTotal(avgOf(data.totalsOfClass(classId)));
        vo.setGradeAvgTotal(avgOf(data.totals()));
        for (SubjectScoreVO sv : row.getSubjects()) {
            if (sv.getScore() == null) {
                continue;
            }
            sv.setClassAvg(BigDecimal.valueOf(stat(data.ofClassSubject(classId, sv.getSubjectId()), sv.getFullScore()).avg())
                    .setScale(1, RoundingMode.HALF_UP));
            sv.setGradeAvg(BigDecimal.valueOf(stat(data.ofSubject(sv.getSubjectId()), sv.getFullScore()).avg())
                    .setScale(1, RoundingMode.HALF_UP));
        }
        return vo;
    }

    private StudentTotalVO toStudentTotal(ScoreTotal total, List<Score> classScores, List<Subject> subjects,
                                          Map<Long, User> students, BigDecimal maxTotal) {
        StudentTotalVO vo = new StudentTotalVO();
        User student = students.get(total.getStudentId());
        vo.setStudentId(total.getStudentId());
        vo.setStudentNo(student == null ? null : student.getStudentNo());
        vo.setStudentName(student == null ? null : student.getRealName());
        vo.setTotalScore(total.getTotalScore());
        vo.setTotalRate(rate(total.getTotalScore(), maxTotal));
        vo.setClassRank(total.getClassRank());
        vo.setGradeRank(total.getGradeRank());
        Map<Long, Score> mine = classScores.stream().filter(s -> s.getStudentId().equals(total.getStudentId()))
                .collect(Collectors.toMap(Score::getSubjectId, s -> s, (a, b) -> a));
        int absent = 0;
        int weak = 0;
        for (Subject subject : subjects) {
            Score s = mine.get(subject.getId());
            if (s == null) {
                continue;
            }
            if (s.getScore() == null) {
                absent++;
            } else if (s.getScore().compareTo(subject.getFullScore().multiply(PASS_LINE)) < 0) {
                weak++;
            }
        }
        vo.setAbsentSubjects(absent);
        vo.setWeakSubjects(weak);
        List<String> reasons = new ArrayList<>();
        if (vo.getTotalRate() != null && vo.getTotalRate() < 50) {
            reasons.add("总分得分率偏低");
        }
        if (weak >= 3) {
            reasons.add(weak + " 门学科未达及格线");
        }
        if (absent >= 2) {
            reasons.add(absent + " 门学科缺考");
        }
        vo.setReason(reasons.isEmpty() ? null : String.join("；", reasons));
        return vo;
    }

    private Stat stat(List<Score> scores, BigDecimal fullScore) {
        List<BigDecimal> values = scores.stream().map(Score::getScore).filter(Objects::nonNull).toList();
        if (values.isEmpty()) {
            return new Stat(0, null, null, 0, 0, 0);
        }
        BigDecimal passLine = fullScore.multiply(PASS_LINE);
        BigDecimal excellentLine = fullScore.multiply(EXCELLENT_LINE);
        double sum = 0;
        long pass = 0;
        long excellent = 0;
        for (BigDecimal v : values) {
            sum += v.doubleValue();
            if (v.compareTo(passLine) >= 0) {
                pass++;
            }
            if (v.compareTo(excellentLine) >= 0) {
                excellent++;
            }
        }
        return new Stat(round2(sum / values.size()),
                values.stream().max(Comparator.naturalOrder()).orElse(null),
                values.stream().min(Comparator.naturalOrder()).orElse(null),
                values.size(), pass, excellent);
    }

    /** 得分率（0-100，保留一位小数） */
    private double rate(BigDecimal score, BigDecimal fullScore) {
        if (score == null || fullScore == null || fullScore.signum() == 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(score.doubleValue() * 100 / fullScore.doubleValue())
                .setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private String levelOf(double scoreRate) {
        if (scoreRate >= 85) {
            return "优秀";
        }
        if (scoreRate >= 70) {
            return "良好";
        }
        if (scoreRate >= 60) {
            return "中等";
        }
        if (scoreRate >= 50) {
            return "有待提高";
        }
        return "需重点关注";
    }

    private double percent(long part, int total) {
        return total == 0 ? 0.0 : round1(part * 100.0 / total);
    }

    private BigDecimal avgOf(List<ScoreTotal> totals) {
        if (totals == null || totals.isEmpty()) {
            return null;
        }
        BigDecimal sum = totals.stream().map(ScoreTotal::getTotalScore).reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(totals.size()), 1, RoundingMode.HALF_UP);
    }

    /** 成绩是否在 [0, 满分] 范围内 */
    static boolean inRange(BigDecimal score, BigDecimal fullScore) {
        return score.signum() >= 0 && score.compareTo(fullScore) <= 0;
    }

    private String plain(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    private double round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private double round2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private String trimToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
