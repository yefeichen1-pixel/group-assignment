package com.hsp.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hsp.common.BusinessException;
import com.hsp.common.enums.Role;
import com.hsp.system.dto.TeachingSaveRequest;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.Subject;
import com.hsp.system.entity.Teaching;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.TeachingMapper;
import com.hsp.system.mapper.UserMapper;
import com.hsp.system.vo.TeachingVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 教师任课关系服务
 */
@Service
@RequiredArgsConstructor
public class TeachingService {

    private final TeachingMapper teachingMapper;
    private final UserMapper userMapper;
    private final ClazzService clazzService;
    private final SubjectService subjectService;

    /** 查询任课关系（classId / teacherId 至少一个） */
    public List<TeachingVO> list(Long classId, Long teacherId) {
        List<Teaching> list = teachingMapper.selectList(Wrappers.<Teaching>lambdaQuery()
                .eq(classId != null, Teaching::getClassId, classId)
                .eq(teacherId != null, Teaching::getTeacherId, teacherId)
                .orderByAsc(Teaching::getClassId).orderByAsc(Teaching::getSubjectId));
        return toVOs(list);
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveForClass(TeachingSaveRequest req) {
        Clazz clazz = clazzService.get(req.getClassId());
        // 同一班级同一科目只能有一位任课教师
        Set<Long> subjectIds = new HashSet<>();
        for (TeachingSaveRequest.Item item : req.getItems()) {
            User teacher = userMapper.selectById(item.getTeacherId());
            if (teacher == null || !Role.TEACHER.name().equals(teacher.getRole())) {
                throw BusinessException.param("所选教师不存在或不是教师账号");
            }
            subjectService.get(item.getSubjectId());
            if (!subjectIds.add(item.getSubjectId())) {
                throw BusinessException.param("同一班级的同一科目只能安排一位任课教师");
            }
        }
        teachingMapper.delete(Wrappers.<Teaching>lambdaQuery().eq(Teaching::getClassId, clazz.getId()));
        for (TeachingSaveRequest.Item item : req.getItems()) {
            Teaching teaching = new Teaching();
            teaching.setClassId(clazz.getId());
            teaching.setTeacherId(item.getTeacherId());
            teaching.setSubjectId(item.getSubjectId());
            teachingMapper.insert(teaching);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Teaching teaching = teachingMapper.selectById(id);
        if (teaching == null) {
            throw BusinessException.notFound("任课记录不存在");
        }
        teachingMapper.deleteById(id);
    }

    public List<TeachingVO> toVOs(List<Teaching> list) {
        if (list == null || list.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> teacherIds = list.stream().map(Teaching::getTeacherId).collect(Collectors.toSet());
        Map<Long, User> teachers = new HashMap<>();
        userMapper.selectBatchIds(teacherIds).forEach(t -> teachers.put(t.getId(), t));
        Map<Long, Subject> subjects = subjectService.mapByIds(list.stream().map(Teaching::getSubjectId).toList());
        Map<Long, Clazz> classes = clazzService.mapByIds(list.stream().map(Teaching::getClassId).toList());
        List<TeachingVO> result = new ArrayList<>();
        for (Teaching t : list) {
            TeachingVO vo = new TeachingVO();
            vo.setId(t.getId());
            vo.setTeacherId(t.getTeacherId());
            User teacher = teachers.get(t.getTeacherId());
            vo.setTeacherName(teacher == null ? null : teacher.getRealName());
            vo.setSubjectId(t.getSubjectId());
            Subject subject = subjects.get(t.getSubjectId());
            vo.setSubjectName(subject == null ? null : subject.getSubjectName());
            vo.setClassId(t.getClassId());
            Clazz clazz = classes.get(t.getClassId());
            vo.setClassName(clazz == null ? null : clazz.getClassName());
            vo.setHeadTeacher(clazz != null && t.getTeacherId().equals(clazz.getHeadTeacherId()));
            vo.setCreatedTime(t.getCreatedTime());
            result.add(vo);
        }
        return result;
    }
}
