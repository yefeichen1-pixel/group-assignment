package com.hsp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hsp.common.BusinessException;
import com.hsp.common.PageResult;
import com.hsp.common.enums.Role;
import com.hsp.common.util.ExcelUtil;
import com.hsp.config.AppProperties;
import com.hsp.modules.growth.entity.GrowthRecord;
import com.hsp.modules.growth.entity.TermComment;
import com.hsp.modules.growth.mapper.GrowthRecordMapper;
import com.hsp.modules.growth.mapper.TermCommentMapper;
import com.hsp.modules.homework.entity.Homework;
import com.hsp.modules.homework.entity.HomeworkSubmission;
import com.hsp.modules.homework.mapper.HomeworkMapper;
import com.hsp.modules.homework.mapper.HomeworkSubmissionMapper;
import com.hsp.modules.leave.entity.LeaveRequest;
import com.hsp.modules.leave.mapper.LeaveRequestMapper;
import com.hsp.modules.message.entity.MessageReply;
import com.hsp.modules.message.entity.MessageThread;
import com.hsp.modules.message.mapper.MessageReplyMapper;
import com.hsp.modules.message.mapper.MessageThreadMapper;
import com.hsp.modules.score.entity.Score;
import com.hsp.modules.score.mapper.ScoreMapper;
import com.hsp.security.LoginProtectionService;
import com.hsp.security.UserContext;
import com.hsp.system.dto.UserQuery;
import com.hsp.system.dto.UserSaveRequest;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.Teaching;
import com.hsp.system.entity.User;
import com.hsp.system.excel.StudentImportRow;
import com.hsp.system.excel.UserExportRow;
import com.hsp.system.mapper.ClazzMapper;
import com.hsp.system.mapper.TeachingMapper;
import com.hsp.system.mapper.UserMapper;
import com.hsp.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.regex.Pattern;

/**
 * 账号管理服务（学校管理员）：四方账号的增删改查、重置密码、启停、批量导入、导出
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{2,19}$");

    private final UserMapper userMapper;
    private final UserService userService;
    private final ClazzService clazzService;
    private final ClazzMapper clazzMapper;
    private final TeachingMapper teachingMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final LoginProtectionService loginProtection;
    private final AppProperties props;
    private final HomeworkMapper homeworkMapper;
    private final ScoreMapper scoreMapper;
    private final HomeworkSubmissionMapper homeworkSubmissionMapper;
    private final LeaveRequestMapper leaveRequestMapper;
    private final GrowthRecordMapper growthRecordMapper;
    private final TermCommentMapper termCommentMapper;
    private final MessageThreadMapper messageThreadMapper;
    private final MessageReplyMapper messageReplyMapper;

    // ------------------------------------------------------------------
    // 查询
    // ------------------------------------------------------------------

    public PageResult<UserVO> page(UserQuery query) {
        LambdaQueryWrapper<User> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(StringUtils.hasText(query.getRole()), User::getRole, query.getRole())
                .eq(query.getClassId() != null, User::getClassId, query.getClassId())
                .eq(query.getStatus() != null, User::getStatus, query.getStatus());
        String keyword = StringUtils.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        if (keyword != null) {
            // 关键字可能是家长对应的孩子姓名
            List<Long> childIds = userMapper.selectList(Wrappers.<User>lambdaQuery()
                            .select(User::getId)
                            .eq(User::getRole, Role.STUDENT.name())
                            .like(User::getRealName, keyword))
                    .stream().map(User::getId).toList();
            wrapper.and(w -> {
                w.like(User::getUsername, keyword).or().like(User::getRealName, keyword)
                        .or().like(User::getStudentNo, keyword).or().like(User::getPhone, keyword);
                if (!childIds.isEmpty()) {
                    w.or().in(User::getStudentId, childIds);
                }
            });
        }
        wrapper.orderByDesc(User::getCreatedTime).orderByDesc(User::getId);
        Page<User> page = userMapper.selectPage(query.mpPage(), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), userService.toVOs(page.getRecords()));
    }

    // ------------------------------------------------------------------
    // 新增 / 修改
    // ------------------------------------------------------------------

    @Transactional(rollbackFor = Exception.class)
    public Long save(UserSaveRequest req) {
        return req.getId() == null ? create(req) : update(req);
    }

    private Long create(UserSaveRequest req) {
        String username = req.getUsername().trim();
        if (!USERNAME.matcher(username).matches()) {
            throw BusinessException.param("账号需以字母开头，由字母、数字、下划线组成，长度 3-20 位");
        }
        if (userMapper.exists(Wrappers.<User>lambdaQuery().eq(User::getUsername, username))) {
            throw new BusinessException("账号「" + username + "」已存在");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(props.getDefaultPassword()));
        user.setRole(req.getRole().name());
        applyProfile(user, req);
        user.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        userMapper.insert(user);
        return user.getId();
    }

    private Long update(UserSaveRequest req) {
        User user = userService.get(req.getId());
        if (!req.getRole().name().equals(user.getRole())) {
            throw BusinessException.param("账号的角色创建后不可修改");
        }
        if (!req.getUsername().trim().equals(user.getUsername())) {
            throw BusinessException.param("登录账号创建后不可修改");
        }
        if (user.getId().equals(UserContext.getUserId()) && Integer.valueOf(0).equals(req.getStatus())) {
            throw new BusinessException("不能停用当前登录的账号");
        }
        applyProfile(user, req);
        // 使用 UpdateWrapper，以便把置空的字段（如清空手机号）也同步到数据库
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, user.getId())
                .set(User::getRealName, user.getRealName())
                .set(User::getGender, user.getGender())
                .set(User::getPhone, user.getPhone())
                .set(User::getEmail, user.getEmail())
                .set(User::getRemark, user.getRemark())
                .set(User::getStudentNo, user.getStudentNo())
                .set(User::getClassId, user.getClassId())
                .set(User::getStudentId, user.getStudentId())
                .set(req.getStatus() != null, User::getStatus, req.getStatus()));
        return user.getId();
    }

    /** 按角色校验并填充账号资料 */
    private void applyProfile(User user, UserSaveRequest req) {
        Role role = req.getRole();
        user.setRealName(req.getRealName().trim());
        user.setGender(req.getGender() == null ? 0 : req.getGender());
        String phone = trimToNull(req.getPhone());
        if (phone != null && !PHONE.matcher(phone).matches()) {
            throw BusinessException.param("手机号格式不正确");
        }
        String email = trimToNull(req.getEmail());
        if (email != null && !EMAIL.matcher(email).matches()) {
            throw BusinessException.param("邮箱格式不正确");
        }
        user.setPhone(phone);
        user.setEmail(email);
        user.setRemark(trimToNull(req.getRemark()));
        if (role == Role.STUDENT) {
            String studentNo = trimToNull(req.getStudentNo());
            if (studentNo == null || req.getClassId() == null) {
                throw BusinessException.param("学生必须填写学号并选择班级");
            }
            clazzService.get(req.getClassId());
            boolean exists = userMapper.exists(Wrappers.<User>lambdaQuery()
                    .eq(User::getRole, Role.STUDENT.name())
                    .eq(User::getStudentNo, studentNo)
                    .ne(user.getId() != null, User::getId, user.getId()));
            if (exists) {
                throw new BusinessException("学号「" + studentNo + "」已存在");
            }
            user.setStudentNo(studentNo);
            user.setClassId(req.getClassId());
            user.setStudentId(null);
        } else if (role == Role.PARENT) {
            if (req.getStudentId() == null) {
                throw BusinessException.param("请选择家长关联的学生");
            }
            User child = userService.get(req.getStudentId());
            if (!Role.STUDENT.name().equals(child.getRole())) {
                throw BusinessException.param("关联的用户不是学生账号");
            }
            boolean bound = userMapper.exists(Wrappers.<User>lambdaQuery()
                    .eq(User::getRole, Role.PARENT.name())
                    .eq(User::getStudentId, child.getId())
                    .ne(user.getId() != null, User::getId, user.getId()));
            if (bound) {
                throw new BusinessException("学生「" + child.getRealName() + "」已绑定其他家长账号");
            }
            user.setStudentId(child.getId());
            user.setClassId(null);
            user.setStudentNo(null);
        } else {
            user.setClassId(null);
            user.setStudentId(null);
            user.setStudentNo(null);
        }
    }

    // ------------------------------------------------------------------
    // 删除 / 重置密码 / 启停
    // ------------------------------------------------------------------

    /**
     * 删除账号。为保证成绩、沟通记录等业务数据完整，已有业务数据的账号不允许删除，只能停用。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        User user = userService.get(id);
        if (user.getId().equals(UserContext.getUserId())) {
            throw new BusinessException("不能删除当前登录的账号");
        }
        switch (Role.of(user.getRole())) {
            case ADMIN -> {
                long admins = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                        .eq(User::getRole, Role.ADMIN.name()).eq(User::getStatus, 1));
                if (admins <= 1) {
                    throw new BusinessException("系统至少需要保留一个管理员账号");
                }
            }
            case TEACHER -> {
                long headClasses = clazzMapper.selectCount(Wrappers.<Clazz>lambdaQuery()
                        .eq(Clazz::getHeadTeacherId, id));
                if (headClasses > 0) {
                    throw new BusinessException("该教师仍是 " + headClasses + " 个班级的班主任，请先更换班主任");
                }
                long teachings = teachingMapper.selectCount(Wrappers.<Teaching>lambdaQuery().eq(Teaching::getTeacherId, id));
                if (teachings > 0) {
                    throw new BusinessException("该教师仍有任课安排，请先删除其任课记录");
                }
                long homework = homeworkMapper.selectCount(Wrappers.<Homework>lambdaQuery().eq(Homework::getTeacherId, id));
                if (homework > 0) {
                    throw new BusinessException("该教师已发布过作业，存在历史数据，不能删除，可改为停用");
                }
            }
            case STUDENT -> {
                long parents = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                        .eq(User::getRole, Role.PARENT.name()).eq(User::getStudentId, id));
                if (parents > 0) {
                    throw new BusinessException("该学生已绑定家长账号，请先删除家长账号");
                }
                long refs = scoreMapper.selectCount(Wrappers.<Score>lambdaQuery().eq(Score::getStudentId, id))
                        + homeworkSubmissionMapper.selectCount(Wrappers.<HomeworkSubmission>lambdaQuery()
                                .eq(HomeworkSubmission::getStudentId, id))
                        + leaveRequestMapper.selectCount(Wrappers.<LeaveRequest>lambdaQuery()
                                .eq(LeaveRequest::getStudentId, id))
                        + growthRecordMapper.selectCount(Wrappers.<GrowthRecord>lambdaQuery()
                                .eq(GrowthRecord::getStudentId, id))
                        + termCommentMapper.selectCount(Wrappers.<TermComment>lambdaQuery()
                                .eq(TermComment::getStudentId, id));
                if (refs > 0) {
                    throw new BusinessException("该学生已有成绩、作业、请假或成长档案数据，不能删除，可改为停用");
                }
            }
            case PARENT -> {
                long refs = leaveRequestMapper.selectCount(Wrappers.<LeaveRequest>lambdaQuery()
                                .eq(LeaveRequest::getApplicantId, id))
                        + messageThreadMapper.selectCount(Wrappers.<MessageThread>lambdaQuery()
                                .eq(MessageThread::getParentId, id))
                        + messageReplyMapper.selectCount(Wrappers.<MessageReply>lambdaQuery()
                                .eq(MessageReply::getSenderId, id));
                if (refs > 0) {
                    throw new BusinessException("该家长已有请假、留言等沟通记录，为保留家校沟通留痕不能删除，可改为停用");
                }
            }
        }
        userMapper.deleteById(id);
    }

    /** 重置为默认密码；该用户已登录的会话会立即失效 */
    public void resetPassword(Long id) {
        User user = userService.get(id);
        authService.bumpTokenVersion(id, passwordEncoder.encode(props.getDefaultPassword()));
        loginProtection.recordSuccess(user.getUsername());
    }

    public void changeStatus(Long id, Integer status) {
        User user = userService.get(id);
        int target = status == null ? 1 : status;
        if (user.getId().equals(UserContext.getUserId()) && target == 0) {
            throw new BusinessException("不能停用当前登录的账号");
        }
        if (Role.ADMIN.name().equals(user.getRole()) && target == 0) {
            long enabledAdmins = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                    .eq(User::getRole, Role.ADMIN.name()).eq(User::getStatus, 1));
            if (enabledAdmins <= 1) {
                throw new BusinessException("系统至少需要保留一个启用的管理员账号");
            }
        }
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, id).set(User::getStatus, target));
    }

    // ------------------------------------------------------------------
    // Excel 导入 / 导出
    // ------------------------------------------------------------------

    /**
     * 批量导入学生（导入到指定班级），并自动为每名学生创建家长账号（账号为 p+学号）。
     * 模板列：学号、姓名、性别、手机号
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importStudents(Long classId, MultipartFile file) {
        clazzService.get(classId);
        List<StudentImportRow> rows = ExcelUtil.read(file, StudentImportRow.class);
        List<String> errors = new ArrayList<>();
        Set<String> fileNos = new HashSet<>();
        int total = 0;
        int success = 0;
        for (int i = 0; i < rows.size(); i++) {
            int rowNo = i + 2;    // Excel 第 1 行为表头
            StudentImportRow row = rows.get(i);
            String no = trimToNull(row.getStudentNo());
            String name = trimToNull(row.getRealName());
            String gender = trimToNull(row.getGender());
            String phone = trimToNull(row.getPhone());
            if (no == null && name == null) {
                continue;   // 空行
            }
            total++;
            if (no == null || name == null) {
                errors.add("第" + rowNo + "行：学号和姓名不能为空");
                continue;
            }
            if (!fileNos.add(no)) {
                errors.add("第" + rowNo + "行：学号 " + no + " 在文件中重复");
                continue;
            }
            if (userMapper.exists(Wrappers.<User>lambdaQuery().eq(User::getUsername, "s" + no))
                    || userMapper.exists(Wrappers.<User>lambdaQuery()
                            .eq(User::getRole, Role.STUDENT.name()).eq(User::getStudentNo, no))) {
                errors.add("第" + rowNo + "行：学号 " + no + " 已存在");
                continue;
            }
            if (phone != null && !PHONE.matcher(phone).matches()) {
                errors.add("第" + rowNo + "行：手机号格式不正确");
                continue;
            }
            User student = new User();
            student.setUsername("s" + no);
            student.setPassword(passwordEncoder.encode(props.getDefaultPassword()));
            student.setRealName(name);
            student.setRole(Role.STUDENT.name());
            student.setGender("男".equals(gender) ? 1 : "女".equals(gender) ? 2 : 0);
            student.setPhone(phone);
            student.setStudentNo(no);
            student.setClassId(classId);
            student.setStatus(1);
            student.setRemark("批量导入");
            userMapper.insert(student);

            String parentUsername = "p" + no;
            if (!userMapper.exists(Wrappers.<User>lambdaQuery().eq(User::getUsername, parentUsername))) {
                User parent = new User();
                parent.setUsername(parentUsername);
                parent.setPassword(passwordEncoder.encode(props.getDefaultPassword()));
                parent.setRealName(name + "家长");
                parent.setRole(Role.PARENT.name());
                parent.setGender(1);
                parent.setStudentId(student.getId());
                parent.setStatus(1);
                parent.setRemark("导入学生时自动创建");
                userMapper.insert(parent);
            }
            success++;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("success", success);
        result.put("fail", errors.size());
        result.put("errors", errors);
        return result;
    }

    public List<StudentImportRow> importTemplate() {
        StudentImportRow sample = new StudentImportRow();
        sample.setStudentNo("20260401");
        sample.setRealName("张三");
        sample.setGender("男");
        sample.setPhone("13800000000");
        return List.of(sample);
    }

    public List<UserExportRow> exportRows(String role) {
        List<User> users = userMapper.selectList(Wrappers.<User>lambdaQuery()
                .eq(StringUtils.hasText(role), User::getRole, role)
                .orderByAsc(User::getRole).orderByAsc(User::getId));
        List<UserExportRow> rows = new ArrayList<>();
        for (UserVO vo : userService.toVOs(users)) {
            UserExportRow row = new UserExportRow();
            row.setRole(vo.getRole() == null ? null : vo.getRole().getLabel());
            row.setUsername(vo.getUsername());
            row.setRealName(vo.getRealName());
            row.setStudentNo(vo.getStudentNo());
            row.setClassName(vo.getClassName());
            row.setChildName(vo.getStudentName());
            row.setPhone(vo.getPhone());
            row.setStatus(Integer.valueOf(1).equals(vo.getStatus()) ? "正常" : "停用");
            rows.add(row);
        }
        return rows;
    }

    private String trimToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
