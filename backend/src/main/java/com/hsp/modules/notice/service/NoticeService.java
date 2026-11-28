package com.hsp.modules.notice.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hsp.common.BusinessException;
import com.hsp.common.PageResult;
import com.hsp.common.enums.Role;
import com.hsp.common.util.JsonUtil;
import com.hsp.modules.notice.dto.NoticeQuery;
import com.hsp.modules.notice.dto.NoticeSaveRequest;
import com.hsp.modules.notice.entity.Notice;
import com.hsp.modules.notice.entity.NoticeRead;
import com.hsp.modules.notice.mapper.NoticeMapper;
import com.hsp.modules.notice.mapper.NoticeReadMapper;
import com.hsp.modules.notice.vo.NoticeReadStatVO;
import com.hsp.modules.notice.vo.NoticeVO;
import com.hsp.security.LoginUser;
import com.hsp.security.UserContext;
import com.hsp.system.entity.Clazz;
import com.hsp.system.entity.Teaching;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.TeachingMapper;
import com.hsp.system.mapper.UserMapper;
import com.hsp.system.service.ClazzService;
import com.hsp.system.service.NotificationService;
import com.hsp.system.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 通知发布服务
 * <p>
 * 发布范围：ALL 全校 / GRADE 年级 / CLASS 班级。接收人 = 范围内的学生、家长，以及相关教师（班主任或任课）。
 * 每条通知记录阅读情况（notice_read），发布者可查看阅读率并对未读人员发起催阅，解决“信息不对称”。
 */
@Service
@RequiredArgsConstructor
public class NoticeService {

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_PUBLISHED = "PUBLISHED";
    public static final String STATUS_WITHDRAWN = "WITHDRAWN";

    private static final Set<String> NOTICE_TYPES = Set.of("SCHOOL", "GRADE", "CLASS", "ACTIVITY", "URGENT");
    private static final Set<String> SCOPE_TYPES = Set.of("ALL", "GRADE", "CLASS");
    private static final List<String> FAMILY_OR_TEACHER = List.of("TEACHER", "STUDENT", "PARENT");

    private final NoticeMapper noticeMapper;
    private final NoticeReadMapper noticeReadMapper;
    private final UserMapper userMapper;
    private final TeachingMapper teachingMapper;
    private final UserService userService;
    private final ClazzService clazzService;
    private final NotificationService notificationService;

    // ------------------------------------------------------------------
    // 查询
    // ------------------------------------------------------------------

    /** 收件箱：当前用户应阅读的已发布通知（置顶优先，发布时间倒序） */
    public PageResult<NoticeVO> inbox(NoticeQuery query) {
        LoginUser user = UserContext.get();
        Page<Notice> page = noticeMapper.selectPage(query.mpPage(),
                visibleWrapper(user, query.getKeyword(), query.getNoticeType()));
        List<NoticeVO> list = toVOs(page.getRecords(), false);
        fillReadFlag(list, user.userId());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), list);
    }

    /** 未读通知数 */
    public long unreadCount() {
        return countUnreadFor(UserContext.get());
    }

    /** 我发布的（教师 / 管理员），含草稿与已撤回，并返回阅读统计 */
    public PageResult<NoticeVO> mine(NoticeQuery query) {
        LoginUser user = UserContext.get();
        Page<Notice> page = noticeMapper.selectPage(query.mpPage(), Wrappers.<Notice>lambdaQuery()
                .eq(Notice::getPublisherId, user.userId())
                .like(StringUtils.hasText(query.getKeyword()), Notice::getTitle, query.getKeyword())
                .eq(StringUtils.hasText(query.getNoticeType()), Notice::getNoticeType, query.getNoticeType())
                .eq(StringUtils.hasText(query.getStatus()), Notice::getStatus, query.getStatus())
                .orderByDesc(Notice::getUpdatedTime));
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), toVOs(page.getRecords(), true));
    }

    /** 通知详情：接收人打开详情即记为已读 */
    public NoticeVO detail(Long id) {
        LoginUser user = UserContext.get();
        Notice notice = get(id);
        boolean owner = user.isAdmin() || user.userId().equals(notice.getPublisherId());
        if (!owner) {
            if (!STATUS_PUBLISHED.equals(notice.getStatus())) {
                throw BusinessException.notFound("通知不存在或尚未发布");
            }
            Long visible = noticeMapper.selectCount(
                    visibleWrapper(user, null, null).eq(Notice::getId, id));
            if (visible == null || visible == 0) {
                throw BusinessException.forbidden("您不在该通知的接收范围内");
            }
            markRead(id, user.userId());
        }
        NoticeVO vo = toVOs(List.of(notice), owner).get(0);
        vo.setRead(owner ? null : true);
        return vo;
    }

    /** 阅读统计：应读人数、已读人数、未读名单（发布者 / 管理员） */
    public NoticeReadStatVO readStats(Long id) {
        Notice notice = getOwned(id);
        List<User> unread = unreadUsers(notice);
        int total = recipients(notice).size();
        NoticeReadStatVO vo = new NoticeReadStatVO();
        vo.setNoticeId(id);
        vo.setRecipientCount((long) total);
        vo.setReadCount((long) (total - unread.size()));
        vo.setReadRate(total == 0 ? 0.0
                : BigDecimal.valueOf((total - unread.size()) * 100.0 / total).setScale(1, RoundingMode.HALF_UP).doubleValue());
        vo.setUnreadUsers(userService.toVOs(unread));
        return vo;
    }

    /** 催阅：给尚未阅读的接收人发送站内提醒，返回提醒人数 */
    public int remind(Long id) {
        Notice notice = getOwned(id);
        if (!STATUS_PUBLISHED.equals(notice.getStatus())) {
            throw new BusinessException("仅已发布的通知可以催阅");
        }
        List<User> unread = unreadUsers(notice);
        notificationService.pushTo(unread, NotificationService.TYPE_NOTICE, "通知阅读提醒",
                "请及时阅读通知：《" + notice.getTitle() + "》", "/{r}/notice/" + id, id);
        return unread.size();
    }

    // ------------------------------------------------------------------
    // 发布与管理
    // ------------------------------------------------------------------

    /** 新增或修改通知；publish=true 时直接发布 */
    @Transactional(rollbackFor = Exception.class)
    public Long save(NoticeSaveRequest req) {
        validateScope(req);
        boolean published = Boolean.TRUE.equals(req.getPublish());
        Notice notice = req.getId() == null ? new Notice() : getOwned(req.getId());
        boolean wasPublished = STATUS_PUBLISHED.equals(notice.getStatus());

        notice.setTitle(req.getTitle().trim());
        notice.setContent(req.getContent());
        notice.setNoticeType(req.getNoticeType());
        notice.setScopeType(req.getScopeType());
        notice.setTargetGrade("GRADE".equals(req.getScopeType()) ? req.getTargetGrade() : null);
        notice.setTargetClassId("CLASS".equals(req.getScopeType()) ? req.getTargetClassId() : null);
        notice.setAttachments(JsonUtil.fromAttachments(req.getAttachments()));
        notice.setIsTop(Boolean.TRUE.equals(req.getIsTop()) ? 1 : 0);
        if (notice.getPublisherId() == null) {
            notice.setPublisherId(UserContext.getUserId());
        }
        if (published) {
            notice.setStatus(STATUS_PUBLISHED);
            if (notice.getPublishTime() == null) {
                notice.setPublishTime(LocalDateTime.now());
            }
        } else if (!wasPublished) {
            notice.setStatus(STATUS_DRAFT);
        }
        if (notice.getId() == null) {
            noticeMapper.insert(notice);
        } else {
            // 发布范围等字段可能被置空，使用 UpdateWrapper 全量更新
            noticeMapper.update(null, Wrappers.<Notice>lambdaUpdate()
                    .eq(Notice::getId, notice.getId())
                    .set(Notice::getTitle, notice.getTitle())
                    .set(Notice::getContent, notice.getContent())
                    .set(Notice::getNoticeType, notice.getNoticeType())
                    .set(Notice::getScopeType, notice.getScopeType())
                    .set(Notice::getTargetGrade, notice.getTargetGrade())
                    .set(Notice::getTargetClassId, notice.getTargetClassId())
                    .set(Notice::getAttachments, notice.getAttachments())
                    .set(Notice::getIsTop, notice.getIsTop())
                    .set(Notice::getStatus, notice.getStatus())
                    .set(Notice::getPublishTime, notice.getPublishTime()));
        }
        if (published && !wasPublished) {
            notifyRecipients(notice);
        }
        return notice.getId();
    }

    /** 发布草稿 */
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id) {
        Notice notice = getOwned(id);
        if (STATUS_PUBLISHED.equals(notice.getStatus())) {
            throw new BusinessException("该通知已发布");
        }
        noticeMapper.update(null, Wrappers.<Notice>lambdaUpdate()
                .eq(Notice::getId, id)
                .set(Notice::getStatus, STATUS_PUBLISHED)
                .set(Notice::getPublishTime, LocalDateTime.now()));
        notice.setStatus(STATUS_PUBLISHED);
        notifyRecipients(notice);
    }

    /** 撤回已发布的通知（接收人不再可见，阅读记录保留） */
    public void withdraw(Long id) {
        Notice notice = getOwned(id);
        if (!STATUS_PUBLISHED.equals(notice.getStatus())) {
            throw new BusinessException("仅已发布的通知可以撤回");
        }
        noticeMapper.update(null, Wrappers.<Notice>lambdaUpdate()
                .eq(Notice::getId, id).set(Notice::getStatus, STATUS_WITHDRAWN).set(Notice::getIsTop, 0));
    }

    public void top(Long id, boolean top) {
        Notice notice = getOwned(id);
        if (top && !STATUS_PUBLISHED.equals(notice.getStatus())) {
            throw new BusinessException("仅已发布的通知可以置顶");
        }
        noticeMapper.update(null, Wrappers.<Notice>lambdaUpdate()
                .eq(Notice::getId, id).set(Notice::getIsTop, top ? 1 : 0));
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        getOwned(id);
        noticeReadMapper.delete(Wrappers.<NoticeRead>lambdaQuery().eq(NoticeRead::getNoticeId, id));
        noticeMapper.deleteById(id);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    private void validateScope(NoticeSaveRequest req) {
        if (!NOTICE_TYPES.contains(req.getNoticeType())) {
            throw BusinessException.param("通知类型不正确");
        }
        if (!SCOPE_TYPES.contains(req.getScopeType())) {
            throw BusinessException.param("发布范围不正确");
        }
        LoginUser user = UserContext.get();
        switch (req.getScopeType()) {
            case "ALL" -> {
                if (!user.isAdmin()) {
                    throw BusinessException.forbidden("只有学校管理员可以发布全校通知");
                }
            }
            case "GRADE" -> {
                if (!StringUtils.hasText(req.getTargetGrade())) {
                    throw BusinessException.param("请选择目标年级");
                }
                if (clazzService.listByGrade(req.getTargetGrade()).isEmpty()) {
                    throw BusinessException.param("年级「" + req.getTargetGrade() + "」下没有班级");
                }
                if (user.isTeacher()) {
                    List<String> grades = clazzService.listByIds(clazzService.teacherClassIds(user.userId()))
                            .stream().map(Clazz::getGradeName).distinct().toList();
                    if (!grades.contains(req.getTargetGrade())) {
                        throw BusinessException.forbidden("您只能向所任教年级发布通知");
                    }
                }
            }
            case "CLASS" -> {
                if (req.getTargetClassId() == null) {
                    throw BusinessException.param("请选择目标班级");
                }
                clazzService.get(req.getTargetClassId());
                if (user.isTeacher()) {
                    clazzService.checkTeacherAccess(user.userId(), req.getTargetClassId());
                }
            }
            default -> throw BusinessException.param("发布范围不正确");
        }
    }

    /** 给接收人发送站内消息 */
    private void notifyRecipients(Notice notice) {
        List<User> users = recipients(notice);
        if (users.isEmpty()) {
            return;
        }
        notificationService.pushTo(users, NotificationService.TYPE_NOTICE, "新通知：" + notice.getTitle(),
                notice.getContent(), "/{r}/notice/" + notice.getId(), notice.getId());
    }

    private Notice get(Long id) {
        Notice notice = id == null ? null : noticeMapper.selectById(id);
        if (notice == null) {
            throw BusinessException.notFound("通知不存在");
        }
        return notice;
    }

    /** 仅发布者本人或管理员可管理 */
    private Notice getOwned(Long id) {
        Notice notice = get(id);
        LoginUser user = UserContext.get();
        if (!user.isAdmin() && !user.userId().equals(notice.getPublisherId())) {
            throw BusinessException.forbidden("只能管理自己发布的通知");
        }
        return notice;
    }

    /**
     * 计算通知的接收人：范围内的学生、家长，以及班主任 / 任课教师。
     */
    public List<User> recipients(Notice notice) {
        if ("ALL".equals(notice.getScopeType())) {
            return userMapper.selectList(Wrappers.<User>lambdaQuery()
                    .in(User::getRole, FAMILY_OR_TEACHER).eq(User::getStatus, 1));
        }
        List<Long> classIds = "GRADE".equals(notice.getScopeType())
                ? clazzService.listByGrade(notice.getTargetGrade()).stream().map(Clazz::getId).toList()
                : (notice.getTargetClassId() == null ? List.of() : List.of(notice.getTargetClassId()));
        if (classIds.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> teacherIds = new LinkedHashSet<>();
        clazzService.listByIds(classIds).forEach(c -> {
            if (c.getHeadTeacherId() != null) {
                teacherIds.add(c.getHeadTeacherId());
            }
        });
        teachingMapper.selectList(Wrappers.<Teaching>lambdaQuery().in(Teaching::getClassId, classIds))
                .forEach(t -> teacherIds.add(t.getTeacherId()));

        List<User> result = new ArrayList<>();
        if (!teacherIds.isEmpty()) {
            result.addAll(userMapper.selectList(Wrappers.<User>lambdaQuery()
                    .in(User::getId, teacherIds).eq(User::getRole, Role.TEACHER.name()).eq(User::getStatus, 1)));
        }
        List<User> students = userMapper.selectList(Wrappers.<User>lambdaQuery()
                .eq(User::getRole, Role.STUDENT.name()).in(User::getClassId, classIds).eq(User::getStatus, 1));
        result.addAll(students);
        if (!students.isEmpty()) {
            result.addAll(userMapper.selectList(Wrappers.<User>lambdaQuery()
                    .eq(User::getRole, Role.PARENT.name())
                    .in(User::getStudentId, students.stream().map(User::getId).toList())
                    .eq(User::getStatus, 1)));
        }
        return result;
    }

    private List<User> unreadUsers(Notice notice) {
        Set<Long> readIds = noticeReadMapper.selectList(Wrappers.<NoticeRead>lambdaQuery()
                        .select(NoticeRead::getUserId).eq(NoticeRead::getNoticeId, notice.getId()))
                .stream().map(NoticeRead::getUserId).collect(Collectors.toSet());
        return recipients(notice).stream().filter(u -> !readIds.contains(u.getId())).toList();
    }

    private void markRead(Long noticeId, Long userId) {
        boolean exists = noticeReadMapper.exists(Wrappers.<NoticeRead>lambdaQuery()
                .eq(NoticeRead::getNoticeId, noticeId).eq(NoticeRead::getUserId, userId));
        if (!exists) {
            NoticeRead read = new NoticeRead();
            read.setNoticeId(noticeId);
            read.setUserId(userId);
            read.setReadTime(LocalDateTime.now());
            noticeReadMapper.insert(read);
        }
    }

    /**
     * 当前用户可见的已发布通知条件：
     * 全校通知；年级通知且用户所在（任教）班级属于该年级；班级通知且用户属于该班级。
     */
    private LambdaQueryWrapper<Notice> visibleWrapper(LoginUser user, String keyword, String noticeType) {
        LambdaQueryWrapper<Notice> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(Notice::getStatus, STATUS_PUBLISHED);
        if (!user.isAdmin()) {
            List<Long> classIds = user.isTeacher()
                    ? clazzService.teacherClassIds(user.userId())
                    : (user.classId() == null ? List.of() : List.of(user.classId()));
            List<String> grades = clazzService.listByIds(classIds).stream()
                    .map(Clazz::getGradeName).distinct().toList();
            wrapper.and(q -> q.eq(Notice::getScopeType, "ALL")
                    .or(x -> x.eq(Notice::getScopeType, "GRADE")
                            .in(!grades.isEmpty(), Notice::getTargetGrade, grades)
                            .apply(grades.isEmpty(), "1 = 0"))
                    .or(x -> x.eq(Notice::getScopeType, "CLASS")
                            .in(!classIds.isEmpty(), Notice::getTargetClassId, classIds)
                            .apply(classIds.isEmpty(), "1 = 0")));
        }
        wrapper.like(StringUtils.hasText(keyword), Notice::getTitle, keyword)
                .eq(StringUtils.hasText(noticeType), Notice::getNoticeType, noticeType)
                .orderByDesc(Notice::getIsTop)
                .orderByDesc(Notice::getPublishTime);
        return wrapper;
    }

    private List<NoticeVO> toVOs(List<Notice> notices, boolean withStats) {
        List<NoticeVO> result = new ArrayList<>();
        if (notices == null || notices.isEmpty()) {
            return result;
        }
        Map<Long, User> users = userService.mapByIds(notices.stream().map(Notice::getPublisherId).toList());
        Map<Long, Clazz> classes = clazzService.mapByIds(
                notices.stream().map(Notice::getTargetClassId).filter(Objects::nonNull).toList());
        Map<Long, Long> readCounts = withStats ? readCounts(notices) : Map.of();
        for (Notice n : notices) {
            NoticeVO vo = new NoticeVO();
            BeanUtils.copyProperties(n, vo, "attachments");
            vo.setAttachments(JsonUtil.toAttachments(n.getAttachments()));
            User publisher = users.get(n.getPublisherId());
            vo.setPublisherName(publisher == null ? null : publisher.getRealName());
            Clazz clazz = classes.get(n.getTargetClassId());
            vo.setTargetClassName(clazz == null ? null : clazz.getClassName());
            if (withStats) {
                vo.setReadCount(readCounts.getOrDefault(n.getId(), 0L));
                vo.setRecipientCount((long) recipients(n).size());
            }
            result.add(vo);
        }
        return result;
    }

    private Map<Long, Long> readCounts(List<Notice> notices) {
        Map<Long, Long> map = new HashMap<>();
        List<Long> ids = notices.stream().map(Notice::getId).toList();
        for (Map<String, Object> row : noticeReadMapper.selectMaps(new QueryWrapper<NoticeRead>()
                .select("notice_id AS noticeId", "COUNT(*) AS cnt")
                .in("notice_id", ids)
                .groupBy("notice_id"))) {
            Object noticeId = row.get("noticeId");
            Object cnt = row.get("cnt");
            if (noticeId != null && cnt != null) {
                map.put(((Number) noticeId).longValue(), ((Number) cnt).longValue());
            }
        }
        return map;
    }

    private void fillReadFlag(List<NoticeVO> list, Long userId) {
        if (list.isEmpty()) {
            return;
        }
        Set<Long> readIds = noticeReadMapper.selectList(Wrappers.<NoticeRead>lambdaQuery()
                        .select(NoticeRead::getNoticeId)
                        .eq(NoticeRead::getUserId, userId)
                        .in(NoticeRead::getNoticeId, list.stream().map(NoticeVO::getId).toList()))
                .stream().map(NoticeRead::getNoticeId).collect(Collectors.toSet());
        list.forEach(vo -> vo.setRead(readIds.contains(vo.getId())));
    }

    /** 供首页统计：指定用户的未读通知数 */
    public long countUnreadFor(LoginUser user) {
        Long count = noticeMapper.selectCount(visibleWrapper(user, null, null)
                .notExists("SELECT 1 FROM notice_read r WHERE r.notice_id = notice.id AND r.user_id = {0}", user.userId()));
        return count == null ? 0 : count;
    }

    /** 管理员首页：近 N 天发布的通知数 */
    public long countPublishedSince(LocalDateTime since) {
        Long count = noticeMapper.selectCount(Wrappers.<Notice>lambdaQuery()
                .eq(Notice::getStatus, STATUS_PUBLISHED).ge(Notice::getPublishTime, since));
        return count == null ? 0 : count;
    }

    /** 管理员首页：各类型通知数量 */
    public Map<String, Long> countByType() {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Map<String, Object> row : noticeMapper.selectMaps(new QueryWrapper<Notice>()
                .select("notice_type AS noticeType", "COUNT(*) AS cnt")
                .eq("status", STATUS_PUBLISHED)
                .groupBy("notice_type"))) {
            map.put(String.valueOf(row.get("noticeType")), ((Number) row.get("cnt")).longValue());
        }
        return map;
    }
}
