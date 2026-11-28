package com.hsp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hsp.common.BusinessException;
import com.hsp.common.PageResult;
import com.hsp.common.enums.Role;
import com.hsp.system.dto.ClassQuery;
import com.hsp.system.dto.ClassSaveRequest;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.Teaching;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.ClazzMapper;
import com.hsp.system.mapper.TeachingMapper;
import com.hsp.system.mapper.UserMapper;
import com.hsp.system.vo.ClazzVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 班级服务：查询、教师与班级的关系判断、班级管理
 */
@Service
@RequiredArgsConstructor
public class ClazzService {

    private final ClazzMapper clazzMapper;
    private final TeachingMapper teachingMapper;
    private final UserMapper userMapper;

    // ------------------------------------------------------------------
    // 基础查询
    // ------------------------------------------------------------------

    public Clazz get(Long id) {
        Clazz clazz = id == null ? null : clazzMapper.selectById(id);
        if (clazz == null) {
            throw BusinessException.notFound("班级不存在");
        }
        return clazz;
    }

    public List<Clazz> listAll() {
        return clazzMapper.selectList(Wrappers.<Clazz>lambdaQuery()
                .orderByDesc(Clazz::getEnrollmentYear).orderByAsc(Clazz::getClassNo));
    }

    public List<Clazz> listByGrade(String gradeName) {
        return clazzMapper.selectList(Wrappers.<Clazz>lambdaQuery()
                .eq(StringUtils.hasText(gradeName), Clazz::getGradeName, gradeName)
                .orderByAsc(Clazz::getClassNo));
    }

    public List<Clazz> listByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        return clazzMapper.selectBatchIds(ids.stream().filter(Objects::nonNull).distinct().toList());
    }

    public Map<Long, Clazz> mapByIds(Collection<Long> ids) {
        return listByIds(ids).stream().collect(Collectors.toMap(Clazz::getId, c -> c, (a, b) -> a, LinkedHashMap::new));
    }

    // ------------------------------------------------------------------
    // 教师与班级的关系
    // ------------------------------------------------------------------

    /** 教师相关的班级ID（担任班主任或任课） */
    public List<Long> teacherClassIds(Long teacherId) {
        Set<Long> ids = new LinkedHashSet<>();
        clazzMapper.selectList(Wrappers.<Clazz>lambdaQuery()
                        .select(Clazz::getId).eq(Clazz::getHeadTeacherId, teacherId))
                .forEach(c -> ids.add(c.getId()));
        teachingMapper.selectList(Wrappers.<Teaching>lambdaQuery()
                        .select(Teaching::getClassId).eq(Teaching::getTeacherId, teacherId))
                .forEach(t -> ids.add(t.getClassId()));
        return new ArrayList<>(ids);
    }

    /** 教师担任班主任的班级ID */
    public List<Long> headClassIds(Long teacherId) {
        return clazzMapper.selectList(Wrappers.<Clazz>lambdaQuery()
                        .select(Clazz::getId).eq(Clazz::getHeadTeacherId, teacherId))
                .stream().map(Clazz::getId).toList();
    }

    public boolean isHeadTeacher(Long teacherId, Long classId) {
        return teacherId != null && classId != null && clazzMapper.exists(
                Wrappers.<Clazz>lambdaQuery().eq(Clazz::getId, classId).eq(Clazz::getHeadTeacherId, teacherId));
    }

    /** 教师是否教某班的某门课 */
    public boolean teaches(Long teacherId, Long classId, Long subjectId) {
        return teachingMapper.exists(Wrappers.<Teaching>lambdaQuery()
                .eq(Teaching::getTeacherId, teacherId)
                .eq(Teaching::getClassId, classId)
                .eq(subjectId != null, Teaching::getSubjectId, subjectId));
    }

    /** 教师是否可访问该班级数据（班主任或任课教师） */
    public boolean canAccess(Long teacherId, Long classId) {
        return classId != null && teacherClassIds(teacherId).contains(classId);
    }

    /** 校验教师对班级的访问权限，无权限抛出 403 */
    public void checkTeacherAccess(Long teacherId, Long classId) {
        if (!canAccess(teacherId, classId)) {
            throw BusinessException.forbidden("您不是该班级的班主任或任课教师");
        }
    }

    // ------------------------------------------------------------------
    // 班级管理（学校管理员）
    // ------------------------------------------------------------------

    public PageResult<ClazzVO> page(ClassQuery query) {
        Page<Clazz> page = clazzMapper.selectPage(query.mpPage(), Wrappers.<Clazz>lambdaQuery()
                .eq(StringUtils.hasText(query.getGradeName()), Clazz::getGradeName, query.getGradeName())
                .like(StringUtils.hasText(query.getKeyword()), Clazz::getClassName, query.getKeyword())
                .orderByDesc(Clazz::getEnrollmentYear).orderByAsc(Clazz::getClassNo));
        List<ClazzVO> list = toVOs(page.getRecords());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), list);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long save(ClassSaveRequest req) {
        String className = req.getClassName().trim();
        if (req.getClassNo() < 1) {
            throw BusinessException.param("班号必须大于 0");
        }
        boolean exists = clazzMapper.exists(Wrappers.<Clazz>lambdaQuery()
                .eq(Clazz::getClassName, className).ne(req.getId() != null, Clazz::getId, req.getId()));
        if (exists) {
            throw new BusinessException("班级名称「" + className + "」已存在");
        }
        if (req.getHeadTeacherId() != null) {
            User teacher = userMapper.selectById(req.getHeadTeacherId());
            if (teacher == null || !Role.TEACHER.name().equals(teacher.getRole())) {
                throw BusinessException.param("班主任必须是教师账号");
            }
        }
        Clazz clazz = req.getId() == null ? new Clazz() : get(req.getId());
        clazz.setClassName(className);
        clazz.setGradeName(req.getGradeName().trim());
        clazz.setClassNo(req.getClassNo());
        clazz.setEnrollmentYear(req.getEnrollmentYear());
        clazz.setHeadTeacherId(req.getHeadTeacherId());
        clazz.setClassroom(trimToNull(req.getClassroom()));
        clazz.setRemark(trimToNull(req.getRemark()));
        if (req.getStatus() != null) {
            clazz.setStatus(req.getStatus());
        }
        if (clazz.getId() == null) {
            if (clazz.getStatus() == null) {
                clazz.setStatus(1);
            }
            clazzMapper.insert(clazz);
        } else {
            clazzMapper.updateById(clazz);
        }
        return clazz.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Clazz clazz = get(id);
        long students = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                .eq(User::getRole, Role.STUDENT.name()).eq(User::getClassId, id));
        if (students > 0) {
            throw new BusinessException("班级「" + clazz.getClassName() + "」下还有 " + students + " 名学生，不能删除");
        }
        long teachings = teachingMapper.selectCount(Wrappers.<Teaching>lambdaQuery().eq(Teaching::getClassId, id));
        if (teachings > 0) {
            throw new BusinessException("班级「" + clazz.getClassName() + "」还有任课安排，不能删除");
        }
        clazzMapper.deleteById(id);
    }

    // ------------------------------------------------------------------
    // 转换
    // ------------------------------------------------------------------

    public ClazzVO toVO(Clazz clazz) {
        return toVOs(List.of(clazz)).get(0);
    }

    /** 补充班主任姓名与学生人数 */
    public List<ClazzVO> toVOs(List<Clazz> list) {
        List<ClazzVO> result = new ArrayList<>();
        if (list == null || list.isEmpty()) {
            return result;
        }
        List<Long> ids = list.stream().map(Clazz::getId).toList();
        Set<Long> teacherIds = list.stream().map(Clazz::getHeadTeacherId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, User> teachers = new HashMap<>();
        if (!teacherIds.isEmpty()) {
            userMapper.selectBatchIds(teacherIds).forEach(t -> teachers.put(t.getId(), t));
        }
        Map<Long, Long> counts = studentCounts(ids);
        for (Clazz c : list) {
            ClazzVO vo = new ClazzVO();
            BeanUtils.copyProperties(c, vo);
            User head = teachers.get(c.getHeadTeacherId());
            vo.setHeadTeacherName(head == null ? null : head.getRealName());
            vo.setStudentCount(counts.getOrDefault(c.getId(), 0L));
            result.add(vo);
        }
        return result;
    }

    /** 各班级在读学生人数 */
    public Map<Long, Long> studentCounts(Collection<Long> classIds) {
        Map<Long, Long> map = new HashMap<>();
        if (classIds == null || classIds.isEmpty()) {
            return map;
        }
        QueryWrapper<User> wrapper = new QueryWrapper<User>()
                .select("class_id AS classId", "COUNT(*) AS cnt")
                .eq("role", Role.STUDENT.name())
                .eq("status", 1)
                .in("class_id", classIds)
                .groupBy("class_id");
        for (Map<String, Object> row : userMapper.selectMaps(wrapper)) {
            Object classId = row.get("classId");
            Object cnt = row.get("cnt");
            if (classId != null && cnt != null) {
                map.put(((Number) classId).longValue(), ((Number) cnt).longValue());
            }
        }
        return map;
    }

    private String trimToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
