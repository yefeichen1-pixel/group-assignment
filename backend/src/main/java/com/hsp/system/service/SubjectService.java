package com.hsp.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hsp.common.BusinessException;
import com.hsp.modules.homework.entity.Homework;
import com.hsp.modules.homework.mapper.HomeworkMapper;
import com.hsp.modules.score.entity.Score;
import com.hsp.modules.score.mapper.ScoreMapper;
import com.hsp.system.dto.SubjectSaveRequest;
import com.hsp.system.entity.Subject;
import com.hsp.system.entity.Teaching;
import com.hsp.system.mapper.SubjectMapper;
import com.hsp.system.mapper.TeachingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 课程科目服务
 */
@Service
@RequiredArgsConstructor
public class SubjectService {

    private final SubjectMapper subjectMapper;
    private final TeachingMapper teachingMapper;
    private final ScoreMapper scoreMapper;
    private final HomeworkMapper homeworkMapper;

    public Subject get(Long id) {
        Subject subject = id == null ? null : subjectMapper.selectById(id);
        if (subject == null) {
            throw BusinessException.notFound("科目不存在");
        }
        return subject;
    }

    /** 启用中的科目（按显示顺序） */
    public List<Subject> listEnabled() {
        return subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                .eq(Subject::getStatus, 1).orderByAsc(Subject::getSortOrder).orderByAsc(Subject::getId));
    }

    public List<Subject> listAll() {
        return subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                .orderByAsc(Subject::getSortOrder).orderByAsc(Subject::getId));
    }

    public Map<Long, Subject> mapByIds(Collection<Long> ids) {
        Map<Long, Subject> map = new LinkedHashMap<>();
        if (ids == null || ids.isEmpty()) {
            return map;
        }
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().toList();
        for (Subject s : subjectMapper.selectBatchIds(distinct)) {
            map.put(s.getId(), s);
        }
        return map;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long save(SubjectSaveRequest req) {
        String name = req.getSubjectName().trim();
        boolean exists = subjectMapper.exists(Wrappers.<Subject>lambdaQuery()
                .eq(Subject::getSubjectName, name).ne(req.getId() != null, Subject::getId, req.getId()));
        if (exists) {
            throw new BusinessException("科目「" + name + "」已存在");
        }
        Subject subject = req.getId() == null ? new Subject() : get(req.getId());
        subject.setSubjectName(name);
        subject.setFullScore(req.getFullScore());
        if (req.getSortOrder() != null) {
            subject.setSortOrder(req.getSortOrder());
        }
        if (req.getStatus() != null) {
            subject.setStatus(req.getStatus());
        }
        if (subject.getId() == null) {
            if (subject.getSortOrder() == null) {
                subject.setSortOrder(99);
            }
            if (subject.getStatus() == null) {
                subject.setStatus(1);
            }
            subjectMapper.insert(subject);
        } else {
            subjectMapper.updateById(subject);
        }
        return subject.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Subject subject = get(id);
        long refs = teachingMapper.selectCount(Wrappers.<Teaching>lambdaQuery().eq(Teaching::getSubjectId, id))
                + scoreMapper.selectCount(Wrappers.<Score>lambdaQuery().eq(Score::getSubjectId, id))
                + homeworkMapper.selectCount(Wrappers.<Homework>lambdaQuery().eq(Homework::getSubjectId, id));
        if (refs > 0) {
            throw new BusinessException("科目「" + subject.getSubjectName() + "」已有任课、成绩或作业数据，不能删除，可改为停用");
        }
        subjectMapper.deleteById(id);
    }
}
