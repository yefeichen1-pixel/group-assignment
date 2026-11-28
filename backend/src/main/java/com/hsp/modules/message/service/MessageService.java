package com.hsp.modules.message.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hsp.common.BusinessException;
import com.hsp.common.PageResult;
import com.hsp.common.enums.Role;
import com.hsp.common.util.JsonUtil;
import com.hsp.modules.message.dto.ReplyRequest;
import com.hsp.modules.message.dto.ThreadCreateRequest;
import com.hsp.modules.message.dto.ThreadQuery;
import com.hsp.modules.message.entity.MessageReply;
import com.hsp.modules.message.entity.MessageThread;
import com.hsp.modules.message.mapper.MessageReplyMapper;
import com.hsp.modules.message.mapper.MessageThreadMapper;
import com.hsp.modules.message.vo.ReplyVO;
import com.hsp.modules.message.vo.ThreadDetailVO;
import com.hsp.modules.message.vo.ThreadVO;
import com.hsp.security.LoginUser;
import com.hsp.security.UserContext;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.UserMapper;
import com.hsp.system.service.AccessService;
import com.hsp.system.service.ClazzService;
import com.hsp.system.service.NotificationService;
import com.hsp.system.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 互动留言服务
 * <p>
 * 家长与教师按“主题”进行沟通，一个主题下可多次往来回复，全部内容长期留存，
 * 解决传统家校沟通（微信群、口头传达）零散、难以留痕的问题。
 */
@Service
@RequiredArgsConstructor
public class MessageService {

    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_REPLIED = "REPLIED";
    public static final String STATUS_CLOSED = "CLOSED";

    private static final Map<String, String> CATEGORY_TEXT = Map.of(
            "CONSULT", "学业咨询", "SUGGEST", "建议意见", "HELP", "求助", "THANKS", "感谢", "OTHER", "其他");

    private final MessageThreadMapper threadMapper;
    private final MessageReplyMapper replyMapper;
    private final UserMapper userMapper;
    private final UserService userService;
    private final ClazzService clazzService;
    private final AccessService accessService;
    private final NotificationService notificationService;

    // ------------------------------------------------------------------
    // 查询
    // ------------------------------------------------------------------

    /** 我的留言主题：家长看自己参与的，教师看自己参与的，管理员看全部 */
    public PageResult<ThreadVO> page(ThreadQuery query) {
        LoginUser user = UserContext.get();
        if (user.isStudent()) {
            return PageResult.of(0, query.pageNo(), query.pageSize(), List.of());
        }
        LambdaQueryWrapper<MessageThread> wrapper = Wrappers.lambdaQuery();
        if (user.isParent()) {
            wrapper.eq(MessageThread::getParentId, user.userId());
        } else if (user.isTeacher()) {
            wrapper.eq(MessageThread::getTeacherId, user.userId());
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            List<Long> studentIds = userMapper.selectList(Wrappers.<User>lambdaQuery()
                            .select(User::getId).like(User::getRealName, kw))
                    .stream().map(User::getId).toList();
            wrapper.and(w -> w.like(MessageThread::getTitle, kw)
                    .or(x -> x.in(!studentIds.isEmpty(), MessageThread::getStudentId, studentIds)
                            .apply(studentIds.isEmpty(), "1 = 0")));
        }
        wrapper.eq(StringUtils.hasText(query.getStatus()), MessageThread::getStatus, query.getStatus())
                .eq(StringUtils.hasText(query.getCategory()), MessageThread::getCategory, query.getCategory())
                .orderByDesc(MessageThread::getLastReplyTime).orderByDesc(MessageThread::getId);
        Page<MessageThread> page = threadMapper.selectPage(query.mpPage(), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), toVOs(page.getRecords(), user));
    }

    /** 我的未读留言条数 */
    public long unreadCount() {
        LoginUser user = UserContext.get();
        if (user.isParent()) {
            return sumUnread("parent_id", user.userId(), "parent_unread");
        }
        if (user.isTeacher()) {
            return sumUnread("teacher_id", user.userId(), "teacher_unread");
        }
        return 0;
    }

    private long sumUnread(String userColumn, Long userId, String unreadColumn) {
        for (Map<String, Object> row : threadMapper.selectMaps(new QueryWrapper<MessageThread>()
                .select("IFNULL(SUM(" + unreadColumn + "), 0) AS cnt")
                .eq(userColumn, userId))) {
            Object cnt = row.get("cnt");
            return cnt instanceof Number n ? n.longValue() : 0L;
        }
        return 0;
    }

    /** 留言详情：返回全部往来回复，并清除我的未读 */
    @Transactional(rollbackFor = Exception.class)
    public ThreadDetailVO detail(Long id) {
        LoginUser user = UserContext.get();
        MessageThread thread = get(id);
        checkParticipant(thread, user);
        List<MessageReply> replies = replyMapper.selectList(Wrappers.<MessageReply>lambdaQuery()
                .eq(MessageReply::getThreadId, id).orderByAsc(MessageReply::getId));
        Set<Long> userIds = new HashSet<>(List.of(thread.getParentId(), thread.getTeacherId()));
        replies.forEach(r -> userIds.add(r.getSenderId()));
        Map<Long, User> users = userService.mapByIds(userIds);
        List<ReplyVO> list = replies.stream().map(r -> {
            ReplyVO vo = new ReplyVO();
            vo.setId(r.getId());
            vo.setThreadId(r.getThreadId());
            vo.setSenderId(r.getSenderId());
            User sender = users.get(r.getSenderId());
            vo.setSenderName(sender == null ? null : sender.getRealName());
            vo.setSenderRole(r.getSenderRole());
            vo.setContent(r.getContent());
            vo.setAttachments(JsonUtil.toAttachments(r.getAttachments()));
            vo.setCreatedTime(r.getCreatedTime());
            vo.setMine(user.userId().equals(r.getSenderId()));
            return vo;
        }).toList();
        if (user.isParent()) {
            threadMapper.update(null, Wrappers.<MessageThread>lambdaUpdate()
                    .eq(MessageThread::getId, id).set(MessageThread::getParentUnread, 0));
            thread.setParentUnread(0);
        } else if (user.isTeacher()) {
            threadMapper.update(null, Wrappers.<MessageThread>lambdaUpdate()
                    .eq(MessageThread::getId, id).set(MessageThread::getTeacherUnread, 0));
            thread.setTeacherUnread(0);
        }
        return new ThreadDetailVO(toVOs(List.of(thread), user).get(0), list);
    }

    // ------------------------------------------------------------------
    // 发起 / 回复 / 关闭
    // ------------------------------------------------------------------

    /**
     * 发起留言。家长发起：接收教师默认为班主任，也可指定该班任课教师；
     * 教师发起：必须指定学生，接收家长为该学生绑定的家长。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ThreadCreateRequest req) {
        if (!CATEGORY_TEXT.containsKey(req.getCategory())) {
            throw BusinessException.param("留言分类不正确");
        }
        LoginUser user = UserContext.get();
        User student;
        User teacher;
        if (user.isParent()) {
            student = accessService.targetStudent(null);
            if (student.getClassId() == null) {
                throw new BusinessException("孩子未分配班级，请联系管理员");
            }
            Long teacherId = req.getTeacherId() != null
                    ? req.getTeacherId() : clazzService.get(student.getClassId()).getHeadTeacherId();
            if (teacherId == null) {
                throw new BusinessException("该班级尚未设置班主任，请选择任课教师");
            }
            teacher = userService.get(teacherId);
            if (!Role.TEACHER.name().equals(teacher.getRole())) {
                throw BusinessException.param("所选用户不是教师");
            }
            if (!clazzService.canAccess(teacherId, student.getClassId())) {
                throw BusinessException.param("所选教师不是该班级的班主任或任课教师");
            }
        } else if (user.isTeacher()) {
            if (req.getStudentId() == null) {
                throw BusinessException.param("请选择学生");
            }
            student = accessService.targetStudent(req.getStudentId());
            teacher = userService.get(user.userId());
        } else {
            throw BusinessException.forbidden("只有家长和教师可以发起留言");
        }
        User parent = userService.parentOf(student.getId());
        if (parent == null) {
            throw new BusinessException("学生「" + student.getRealName() + "」尚未绑定家长账号，无法留言");
        }
        MessageThread thread = new MessageThread();
        thread.setTitle(req.getTitle().trim());
        thread.setCategory(req.getCategory());
        thread.setClassId(student.getClassId());
        thread.setStudentId(student.getId());
        thread.setParentId(parent.getId());
        thread.setTeacherId(teacher.getId());
        thread.setCreatorRole(user.role().name());
        thread.setStatus(STATUS_OPEN);
        boolean fromParent = user.isParent();
        thread.setParentUnread(fromParent ? 0 : 1);
        thread.setTeacherUnread(fromParent ? 1 : 0);
        thread.setLastReplyTime(LocalDateTime.now());
        thread.setLastSenderId(user.userId());
        threadMapper.insert(thread);
        insertReply(thread.getId(), user.userId(), user.role().name(), req.getContent(), null);
        notifyCounterpart(thread, user, "收到新留言");
        return thread.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void reply(Long id, ReplyRequest req) {
        LoginUser user = UserContext.get();
        MessageThread thread = get(id);
        checkParticipant(thread, user);
        boolean fromParent = user.userId().equals(thread.getParentId());
        insertReply(id, user.userId(), user.role().name(), req.getContent(),
                JsonUtil.fromAttachments(req.getAttachments()));
        // 家长回复后主题回到“待回复”；教师回复后为“已回复”
        LambdaUpdateWrapper<MessageThread> update = Wrappers.<MessageThread>lambdaUpdate()
                .eq(MessageThread::getId, id)
                .set(MessageThread::getStatus, fromParent ? STATUS_OPEN : STATUS_REPLIED)
                .set(MessageThread::getLastReplyTime, LocalDateTime.now())
                .set(MessageThread::getLastSenderId, user.userId());
        if (fromParent) {
            update.setSql("teacher_unread = teacher_unread + 1");
        } else {
            update.setSql("parent_unread = parent_unread + 1");
        }
        threadMapper.update(null, update);
        notifyCounterpart(thread, user, "留言有新回复");
    }

    /** 关闭主题（教师或管理员） */
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id) {
        LoginUser user = UserContext.get();
        MessageThread thread = get(id);
        checkParticipant(thread, user);
        if (!user.isAdmin() && !user.userId().equals(thread.getTeacherId())) {
            throw BusinessException.forbidden("只有参与沟通的教师可以关闭留言");
        }
        threadMapper.update(null, Wrappers.<MessageThread>lambdaUpdate()
                .eq(MessageThread::getId, id).set(MessageThread::getStatus, STATUS_CLOSED));
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    private void insertReply(Long threadId, Long senderId, String senderRole, String content, String attachments) {
        MessageReply reply = new MessageReply();
        reply.setThreadId(threadId);
        reply.setSenderId(senderId);
        reply.setSenderRole(senderRole);
        reply.setContent(content.trim());
        reply.setAttachments(attachments);
        replyMapper.insert(reply);
    }

    private void notifyCounterpart(MessageThread thread, LoginUser sender, String prefix) {
        boolean fromParent = sender.userId().equals(thread.getParentId());
        Long to = fromParent ? thread.getTeacherId() : thread.getParentId();
        String link = fromParent ? "/teacher/message/" + thread.getId() : "/parent/message/" + thread.getId();
        notificationService.push(to, NotificationService.TYPE_MESSAGE, prefix,
                sender.realName() + "：" + thread.getTitle(), link, thread.getId());
    }

    private MessageThread get(Long id) {
        MessageThread thread = id == null ? null : threadMapper.selectById(id);
        if (thread == null) {
            throw BusinessException.notFound("留言不存在");
        }
        return thread;
    }

    /** 只有参与留言的家长、教师以及管理员可以查看 */
    private void checkParticipant(MessageThread thread, LoginUser user) {
        if (user.isAdmin()) {
            return;
        }
        boolean participant = user.userId().equals(thread.getParentId()) || user.userId().equals(thread.getTeacherId());
        if (!participant) {
            throw BusinessException.forbidden("您不是该留言的参与人");
        }
    }

    private List<ThreadVO> toVOs(List<MessageThread> list, LoginUser user) {
        List<ThreadVO> result = new ArrayList<>();
        if (list == null || list.isEmpty()) {
            return result;
        }
        Set<Long> userIds = new HashSet<>();
        list.forEach(t -> {
            userIds.add(t.getParentId());
            userIds.add(t.getTeacherId());
            userIds.add(t.getStudentId());
            if (t.getLastSenderId() != null) {
                userIds.add(t.getLastSenderId());
            }
        });
        Map<Long, User> users = userService.mapByIds(userIds);
        Map<Long, Clazz> classes = clazzService.mapByIds(list.stream().map(MessageThread::getClassId).toList());
        Map<Long, Long> replyCounts = new HashMap<>();
        for (Map<String, Object> row : replyMapper.selectMaps(new QueryWrapper<MessageReply>()
                .select("thread_id AS threadId", "COUNT(*) AS cnt")
                .in("thread_id", list.stream().map(MessageThread::getId).toList())
                .groupBy("thread_id"))) {
            Object threadId = row.get("threadId");
            if (threadId != null) {
                replyCounts.put(((Number) threadId).longValue(), ((Number) row.get("cnt")).longValue());
            }
        }
        for (MessageThread t : list) {
            ThreadVO vo = new ThreadVO();
            vo.setId(t.getId());
            vo.setTitle(t.getTitle());
            vo.setCategory(t.getCategory());
            vo.setCategoryName(CATEGORY_TEXT.getOrDefault(t.getCategory(), "其他"));
            vo.setClassId(t.getClassId());
            Clazz clazz = classes.get(t.getClassId());
            vo.setClassName(clazz == null ? null : clazz.getClassName());
            vo.setStudentId(t.getStudentId());
            User student = users.get(t.getStudentId());
            vo.setStudentName(student == null ? null : student.getRealName());
            vo.setParentId(t.getParentId());
            User parent = users.get(t.getParentId());
            vo.setParentName(parent == null ? null : parent.getRealName());
            vo.setTeacherId(t.getTeacherId());
            User teacher = users.get(t.getTeacherId());
            vo.setTeacherName(teacher == null ? null : teacher.getRealName());
            vo.setCreatorRole(t.getCreatorRole());
            vo.setStatus(t.getStatus());
            vo.setParentUnread(t.getParentUnread());
            vo.setTeacherUnread(t.getTeacherUnread());
            vo.setLastReplyTime(t.getLastReplyTime());
            vo.setLastSenderId(t.getLastSenderId());
            User lastSender = users.get(t.getLastSenderId());
            vo.setLastSenderName(lastSender == null ? null : lastSender.getRealName());
            vo.setReplyCount(replyCounts.getOrDefault(t.getId(), 0L));
            vo.setCreatedTime(t.getCreatedTime());
            if (user.userId().equals(t.getParentId())) {
                vo.setUnread(t.getParentUnread());
                vo.setCounterpartId(t.getTeacherId());
                vo.setCounterpartName(vo.getTeacherName());
            } else {
                vo.setUnread(t.getTeacherUnread());
                vo.setCounterpartId(t.getParentId());
                vo.setCounterpartName(vo.getParentName());
            }
            result.add(vo);
        }
        return result;
    }
}
