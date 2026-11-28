package com.hsp.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hsp.common.BusinessException;
import com.hsp.modules.growth.entity.GrowthRecord;
import com.hsp.modules.growth.entity.TermComment;
import com.hsp.modules.growth.mapper.GrowthRecordMapper;
import com.hsp.modules.growth.mapper.TermCommentMapper;
import com.hsp.modules.homework.entity.Homework;
import com.hsp.modules.homework.mapper.HomeworkMapper;
import com.hsp.modules.score.entity.Exam;
import com.hsp.modules.score.mapper.ExamMapper;
import com.hsp.system.dto.TermSaveRequest;
import com.hsp.system.entity.Term;
import com.hsp.system.mapper.TermMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 学年学期服务
 */
@Service
@RequiredArgsConstructor
public class TermService {

    private final TermMapper termMapper;
    private final ExamMapper examMapper;
    private final HomeworkMapper homeworkMapper;
    private final GrowthRecordMapper growthRecordMapper;
    private final TermCommentMapper termCommentMapper;

    public Term get(Long id) {
        Term term = id == null ? null : termMapper.selectById(id);
        if (term == null) {
            throw BusinessException.notFound("学期不存在");
        }
        return term;
    }

    /** 全部学期（新的在前） */
    public List<Term> listAll() {
        return termMapper.selectList(Wrappers.<Term>lambdaQuery().orderByDesc(Term::getStartDate));
    }

    /** 当前学期（未设置时取开学日期最新的学期） */
    public Term current() {
        Term term = termMapper.selectOne(Wrappers.<Term>lambdaQuery().eq(Term::getIsCurrent, 1).last("LIMIT 1"));
        if (term == null) {
            List<Term> all = listAll();
            if (all.isEmpty()) {
                throw new BusinessException("尚未配置学年学期，请管理员先在「学期管理」中添加");
            }
            term = all.get(0);
        }
        return term;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long save(TermSaveRequest req) {
        String name = req.getTermName().trim();
        boolean exists = termMapper.exists(Wrappers.<Term>lambdaQuery()
                .eq(Term::getTermName, name).ne(req.getId() != null, Term::getId, req.getId()));
        if (exists) {
            throw new BusinessException("学期「" + name + "」已存在");
        }
        if (!req.getEndDate().isAfter(req.getStartDate())) {
            throw BusinessException.param("结束日期必须晚于开学日期");
        }
        if (req.getTermType() != 1 && req.getTermType() != 2) {
            throw BusinessException.param("学期类型不正确");
        }
        Term term = req.getId() == null ? new Term() : get(req.getId());
        term.setTermName(name);
        term.setSchoolYear(req.getSchoolYear().trim());
        term.setTermType(req.getTermType());
        term.setStartDate(req.getStartDate());
        term.setEndDate(req.getEndDate());
        if (term.getId() == null) {
            term.setIsCurrent(0);
            termMapper.insert(term);
        } else {
            termMapper.updateById(term);
        }
        return term.getId();
    }

    /** 设为当前学期（同一时间只有一个当前学期） */
    @Transactional(rollbackFor = Exception.class)
    public void setCurrent(Long id) {
        get(id);
        termMapper.update(null, Wrappers.<Term>lambdaUpdate().eq(Term::getIsCurrent, 1).set(Term::getIsCurrent, 0));
        termMapper.update(null, Wrappers.<Term>lambdaUpdate().eq(Term::getId, id).set(Term::getIsCurrent, 1));
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Term term = get(id);
        if (Integer.valueOf(1).equals(term.getIsCurrent())) {
            throw new BusinessException("当前学期不能删除，请先将其他学期设为当前学期");
        }
        long refs = examMapper.selectCount(Wrappers.<Exam>lambdaQuery().eq(Exam::getTermId, id))
                + homeworkMapper.selectCount(Wrappers.<Homework>lambdaQuery().eq(Homework::getTermId, id))
                + growthRecordMapper.selectCount(Wrappers.<GrowthRecord>lambdaQuery().eq(GrowthRecord::getTermId, id))
                + termCommentMapper.selectCount(Wrappers.<TermComment>lambdaQuery().eq(TermComment::getTermId, id));
        if (refs > 0) {
            throw new BusinessException("学期「" + term.getTermName() + "」已有业务数据，不能删除");
        }
        termMapper.deleteById(id);
    }
}
