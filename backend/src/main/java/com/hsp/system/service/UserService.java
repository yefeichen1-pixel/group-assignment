package com.hsp.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hsp.common.BusinessException;
import com.hsp.common.enums.Role;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.ClazzMapper;
import com.hsp.system.mapper.UserMapper;
import com.hsp.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户基础数据服务：查询、转换；账号管理见 {@link AdminUserService}
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final ClazzMapper clazzMapper;

    /** 按 ID 查询，不存在抛出 404 */
    public User get(Long id) {
        User user = id == null ? null : userMapper.selectById(id);
        if (user == null) {
            throw BusinessException.notFound("用户不存在");
        }
        return user;
    }

    public User find(Long id) {
        return id == null ? null : userMapper.selectById(id);
    }

    public List<User> listByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().toList();
        return distinct.isEmpty() ? new ArrayList<>() : userMapper.selectBatchIds(distinct);
    }

    public Map<Long, User> mapByIds(Collection<Long> ids) {
        return listByIds(ids).stream().collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a, LinkedHashMap::new));
    }

    /** 指定角色的全部正常账号 */
    public List<User> listByRole(Role role) {
        return userMapper.selectList(Wrappers.<User>lambdaQuery()
                .eq(User::getRole, role.name()).eq(User::getStatus, 1).orderByAsc(User::getId));
    }

    /** 班级在读学生（按学号排序） */
    public List<User> studentsOfClass(Long classId) {
        if (classId == null) {
            return new ArrayList<>();
        }
        return userMapper.selectList(Wrappers.<User>lambdaQuery()
                .eq(User::getRole, Role.STUDENT.name())
                .eq(User::getClassId, classId)
                .eq(User::getStatus, 1)
                .orderByAsc(User::getStudentNo));
    }

    /** 学生绑定的家长，未绑定返回 null */
    public User parentOf(Long studentId) {
        if (studentId == null) {
            return null;
        }
        return userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getRole, Role.PARENT.name())
                .eq(User::getStudentId, studentId)
                .eq(User::getStatus, 1)
                .last("LIMIT 1"));
    }

    /** 学生本人及其家长（用于发送站内消息） */
    public List<User> familyOf(Long studentId) {
        List<User> list = new ArrayList<>();
        User student = find(studentId);
        if (student != null && student.getStatus() == 1) {
            list.add(student);
        }
        User parent = parentOf(studentId);
        if (parent != null) {
            list.add(parent);
        }
        return list;
    }

    public UserVO toVO(User user) {
        return toVOs(List.of(user)).get(0);
    }

    /** 实体转 VO：补充班级名称、家长对应的孩子姓名 */
    public List<UserVO> toVOs(List<User> users) {
        List<UserVO> result = new ArrayList<>();
        if (users == null || users.isEmpty()) {
            return result;
        }
        Set<Long> classIds = users.stream().map(User::getClassId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> childIds = users.stream().map(User::getStudentId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, User> childMap = mapByIds(childIds);
        // 家长本身不属于班级，其班级名称取孩子所在班级
        childMap.values().forEach(child -> {
            if (child.getClassId() != null) {
                classIds.add(child.getClassId());
            }
        });
        Map<Long, Clazz> classMap = new HashMap<>();
        if (!classIds.isEmpty()) {
            clazzMapper.selectBatchIds(classIds).forEach(c -> classMap.put(c.getId(), c));
        }
        for (User u : users) {
            UserVO vo = new UserVO();
            BeanUtils.copyProperties(u, vo, "password", "role");
            vo.setRole(Role.of(u.getRole()));
            User child = childMap.get(u.getStudentId());
            if (u.getClassId() != null) {
                Clazz clazz = classMap.get(u.getClassId());
                vo.setClassName(clazz == null ? null : clazz.getClassName());
            } else if (child != null && child.getClassId() != null) {
                // 家长的班级信息取孩子所在班级，便于前端按班级查询任课教师等数据
                Clazz clazz = classMap.get(child.getClassId());
                vo.setClassId(child.getClassId());
                vo.setClassName(clazz == null ? null : clazz.getClassName());
            }
            vo.setStudentName(child == null ? null : child.getRealName());
            result.add(vo);
        }
        return result;
    }
}
