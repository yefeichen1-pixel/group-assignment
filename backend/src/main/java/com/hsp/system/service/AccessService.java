package com.hsp.system.service;

import com.hsp.common.BusinessException;
import com.hsp.common.enums.Role;
import com.hsp.security.LoginUser;
import com.hsp.security.UserContext;
import com.hsp.system.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 数据权限校验：统一处理“谁能看哪个班 / 哪个学生”的规则。
 * <p>
 * 规则概要：
 * - 学生 / 家长：只能访问自己（孩子）的数据，忽略请求中传入的 studentId / classId；
 * - 教师：可访问其担任班主任或任课的班级及其学生；
 * - 学校管理员：全部可访问。
 */
@Service
@RequiredArgsConstructor
public class AccessService {

    private final UserService userService;
    private final ClazzService clazzService;

    /**
     * 解析目标学生。学生/家长固定为自己（孩子）；教师/管理员必须指定学生，教师还需具备该学生所在班级的权限。
     */
    public User targetStudent(Long requestedStudentId) {
        LoginUser user = UserContext.get();
        if (user.isFamily()) {
            if (user.studentId() == null) {
                throw new BusinessException("当前账号未关联学生，请联系管理员");
            }
            return userService.get(user.studentId());
        }
        if (requestedStudentId == null) {
            throw BusinessException.param("请选择学生");
        }
        User student = userService.get(requestedStudentId);
        if (!Role.STUDENT.name().equals(student.getRole())) {
            throw BusinessException.param("所选用户不是学生");
        }
        if (user.isTeacher()) {
            clazzService.checkTeacherAccess(user.userId(), student.getClassId());
        }
        return student;
    }

    /** 校验对班级数据的读权限 */
    public void checkClassRead(Long classId) {
        LoginUser user = UserContext.get();
        if (user.isAdmin()) {
            return;
        }
        if (user.isTeacher()) {
            clazzService.checkTeacherAccess(user.userId(), classId);
            return;
        }
        if (user.isFamily() && classId != null && classId.equals(user.classId())) {
            return;
        }
        throw BusinessException.forbidden("无权访问该班级数据");
    }

    /** 校验对班级数据的写权限（班主任、任课教师或管理员） */
    public void checkClassWrite(Long classId) {
        LoginUser user = UserContext.get();
        if (user.isAdmin()) {
            return;
        }
        if (!user.isTeacher()) {
            throw BusinessException.forbidden("无权执行该操作");
        }
        clazzService.checkTeacherAccess(user.userId(), classId);
    }

    /** 当前学生/家长对应的班级ID */
    public Long currentClassId() {
        LoginUser user = UserContext.get();
        if (user.classId() == null) {
            throw new BusinessException("当前账号未关联班级，请联系管理员");
        }
        return user.classId();
    }
}
