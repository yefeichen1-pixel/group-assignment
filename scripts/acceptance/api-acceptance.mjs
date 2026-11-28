/**
 * 接口验收脚本（自动化）
 * ============================================================
 * 覆盖四方角色（学校管理员 / 教师 / 学生 / 家长）的全部核心业务流程与权限边界，
 * 共 80+ 条用例。脚本会向数据库写入测试数据，建议在演示库上执行。
 *
 * 用法（后端已启动）：
 *     node scripts/acceptance/api-acceptance.mjs
 * 可选环境变量：
 *     API_BASE=http://localhost:8080     后端地址
 *
 * 退出码：0 全部通过；1 存在失败用例。
 * 结果同时写入 docs/test-results/api-acceptance-result.json
 */
import { writeFileSync, mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = process.env.API_BASE || 'http://localhost:8080';
const OUT = join(dirname(fileURLToPath(import.meta.url)), '..', '..', 'docs', 'test-results',
  'api-acceptance-result.json');

const results = [];
const startedAt = new Date();

/** 登录并缓存 token */
const tokens = {};
async function login(username, password = '123456') {
  const res = await api('POST', '/api/auth/login', { as: null, body: { username, password } });
  if (res.code !== 200) {
    throw new Error(`登录失败：${username} -> ${res.code} ${res.message}`);
  }
  return res.data.token;
}
async function tokenOf(name) {
  if (!tokens[name]) {
    tokens[name] = await login(name);
  }
  return tokens[name];
}

/** 发送请求。as 为账号名（自动登录），为 null 时不带 token */
async function api(method, path, { as = 'admin', body, query, form, raw = false } = {}) {
  const url = new URL(BASE + path);
  if (query) {
    for (const [k, v] of Object.entries(query)) {
      if (v !== undefined && v !== null) {
        url.searchParams.set(k, String(v));
      }
    }
  }
  const headers = {};
  if (as) {
    headers.Authorization = 'Bearer ' + (as === 'bad-token' ? 'invalid.token.value' : await tokenOf(as));
  }
  let payload;
  if (form) {
    payload = form;
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }
  const res = await fetch(url, { method, headers, body: payload });
  if (raw) {
    return { status: res.status, buffer: Buffer.from(await res.arrayBuffer()) };
  }
  const text = await res.text();
  let json = null;
  try {
    json = JSON.parse(text);
  } catch {
    json = { code: -1, message: '响应不是 JSON：' + text.slice(0, 200) };
  }
  return { status: res.status, code: json.code, message: json.message, data: json.data };
}

/** 记录用例结果 */
function check(name, pass, detail = '') {
  results.push({ name, pass: !!pass, detail: pass ? '' : String(detail) });
  if (!pass) {
    console.log(`  ✗ ${name}${detail ? '  —— ' + detail : ''}`);
  }
  return !!pass;
}
function section(title) {
  console.log(`\n▶ ${title}`);
}
const pad = (n) => String(n).padStart(2, '0');
function fmt(d) {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}
const later = (hours) => new Date(Date.now() + hours * 3600 * 1000);
const stamp = () => new Date().toISOString().slice(11, 19).replace(/:/g, '');
const isXlsx = (buf) => buf.length > 4 && buf[0] === 0x50 && buf[1] === 0x4b;

/** 演示账号：s20260101 余明轩（学号 20260101，高一(1)班，班主任 t001） */
const STUDENT = 's20260101';
const PARENT = 'p20260101';
const STUDENT2 = 's20260102';      // 同班另一名学生
const OTHER_STUDENT = 's20260201'; // 高一(2)班学生
const OTHER_PARENT = 'p20260201';
const HT = 't001';                 // 高一(1)班班主任 王丽（语文）
const MATH = 't002';               // 高一(2)班班主任 李强（数学，任教高一 1-3 班）
const ENGLISH = 't003';            // 高一(3)班班主任 陈静（英语，任教高一 1-3 班 + 高二 1 班）
const PHYSICS = 't004';            // 赵鹏（物理，任教高一 1-3 班 + 高二 1 班）

async function main() {
  console.log(`后端地址：${BASE}`);
  console.log(`开始时间：${fmt(startedAt)}`);

  // =====================================================================
  section('A. 认证与账号安全');
  // =====================================================================
  {
    const ok1 = await api('POST', '/api/auth/login', { as: null, body: { username: 'admin', password: '123456' } });
    check('A01 管理员使用正确密码登录成功并返回 token', ok1.code === 200 && ok1.data.token && ok1.data.user.role === 'ADMIN', JSON.stringify(ok1));
    check('A02 登录结果不包含密码字段', ok1.data && ok1.data.user && !('password' in ok1.data.user));

    const bad = await api('POST', '/api/auth/login', { as: null, body: { username: 'admin', password: 'wrong' } });
    check('A03 密码错误时登录失败且提示“账号或密码错误”', bad.code !== 200 && /账号或密码错误/.test(bad.message), JSON.stringify(bad));

    const none = await api('GET', '/api/auth/me', { as: null });
    check('A04 未携带 token 访问受保护接口返回 401', none.code === 401, JSON.stringify(none));

    const badToken = await api('GET', '/api/auth/me', { as: 'bad-token' });
    check('A05 伪造 token 访问返回 401', badToken.code === 401, JSON.stringify(badToken));

    const me = await api('GET', '/api/auth/me', { as: 'admin' });
    check('A06 /auth/me 返回当前用户信息', me.code === 200 && me.data.username === 'admin' && /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/.test(me.data.createdTime), JSON.stringify(me.data));

    const empty = await api('POST', '/api/auth/login', { as: null, body: { username: '', password: '' } });
    check('A07 参数校验：账号密码为空返回 400 及提示', empty.code === 400 && /请输入/.test(empty.message), JSON.stringify(empty));

    for (const name of [STUDENT, PARENT, HT]) {
      const r = await api('GET', '/api/auth/me', { as: name });
      check(`A08 演示账号 ${name} 可正常登录（角色 ${r.data?.role}）`, r.code === 200 && !!r.data?.role, JSON.stringify(r));
    }

    // 修改密码 -> 新密码登录 -> 改回
    const t = await tokenOf(STUDENT);
    const c1 = await api('PUT', '/api/auth/password', { as: STUDENT, body: { oldPassword: '123456', newPassword: '654321' } });
    const c2 = await api('POST', '/api/auth/login', { as: null, body: { username: STUDENT, password: '654321' } });
    tokens[STUDENT] = c2.data.token;   // 旧令牌已失效，后续请求使用新令牌
    const c3 = await api('PUT', '/api/auth/password', { as: STUDENT, body: { oldPassword: '123456', newPassword: '111111' } });
    const c4 = await api('PUT', '/api/auth/password', { as: STUDENT, body: { oldPassword: '654321', newPassword: '123456' } });
    // 修改密码后旧令牌立即失效：用修改前的 token 访问应返回 401
    const c1b = await fetch(BASE + '/api/auth/me', { headers: { Authorization: 'Bearer ' + t } }).then((r) => r.json());
    check('A09 修改密码后可用新密码登录', c1.code === 200 && c2.code === 200, `${JSON.stringify(c1)} ${JSON.stringify(c2)}`);
    check('A10 原密码错误时不能修改密码', c3.code !== 200 && /原密码不正确/.test(c3.message), JSON.stringify(c3));
    const c5 = await api('POST', '/api/auth/login', { as: null, body: { username: STUDENT, password: '123456' } });
    check('A11 密码已改回 123456 并可登录', c4.code === 200 && c5.code === 200, `${JSON.stringify(c4)} ${JSON.stringify(c5.code)}`);
    check('A12 修改密码后旧令牌立即失效（401）', c1b.code === 401 && /失效/.test(c1b.message), JSON.stringify(c1b));
    tokens[STUDENT] = c5.data.token;

    const p1 = await api('PUT', '/api/auth/profile', { as: STUDENT, body: { phone: '12345' } });
    const p2 = await api('PUT', '/api/auth/profile', { as: STUDENT, body: { phone: '13900001111', email: 'student@example.com' } });
    const p3 = await api('GET', '/api/auth/me', { as: STUDENT });
    check('A13 修改资料：手机号格式错误被拒绝', p1.code === 400, JSON.stringify(p1));
    check('A14 修改资料：合法手机号与邮箱保存成功', p2.code === 200 && p3.data.phone === '13900001111' && p3.data.email === 'student@example.com', JSON.stringify(p3.data));
    await api('PUT', '/api/auth/profile', { as: STUDENT, body: { phone: '', email: '' } });
  }

  // =====================================================================
  section('B. 角色权限边界');
  // =====================================================================
  {
    const r1 = await api('GET', '/api/admin/users', { as: STUDENT });
    check('B01 学生访问管理端接口返回 403', r1.code === 403, JSON.stringify(r1));
    const r2 = await api('GET', '/api/admin/logs', { as: HT });
    check('B02 教师访问管理员专属的操作日志返回 403', r2.code === 403, JSON.stringify(r2));
    const r3 = await api('GET', '/api/admin/users', { as: PARENT });
    check('B03 家长访问管理端接口返回 403', r3.code === 403, JSON.stringify(r3));

    const now = fmt(later(1)).slice(0, 16) + ':00';
    const r4 = await api('POST', '/api/notices', { as: HT, body: { title: '越权测试', content: 'x', noticeType: 'SCHOOL', scopeType: 'ALL', publish: true } });
    check('B04 教师不能发布“全校”通知', r4.code === 403, JSON.stringify(r4));
    const r5 = await api('POST', '/api/notices', { as: HT, body: { title: '越权测试', content: 'x', noticeType: 'CLASS', scopeType: 'CLASS', targetClassId: 4, publish: true } });
    check('B05 教师不能向非自己任教的班级发布通知', r5.code === 403, JSON.stringify(r5));

    const r6 = await api('GET', '/api/leaves/5', { as: PARENT });
    check('B06 家长不能查看其他孩子的请假详情', r6.code === 403, JSON.stringify(r6));
    const r7 = await api('GET', '/api/scores/my?examId=2&studentId=125', { as: PARENT });
    check('B07 家长查询他人成绩时被强制限定为自己孩子（studentId 参数被忽略）', r7.code === 200 && r7.data.subjects.length === 9, JSON.stringify(r7).slice(0, 200));

    const r8 = await api('GET', '/api/scores/entry', { as: HT, query: { examId: 2, classId: 3, subjectId: 1 } });
    check('B08 教师不能进入非任教班级的成绩录入页', r8.code === 403, JSON.stringify(r8));
    const r9 = await api('GET', '/api/scores/entry', { as: HT, query: { examId: 2, classId: 1, subjectId: 2 } });
    check('B09 语文教师不能进入数学成绩录入页', r9.code === 403, JSON.stringify(r9));
    const r10 = await api('GET', '/api/scores/entry', { as: PARENT, query: { examId: 2, classId: 1, subjectId: 1 } });
    check('B10 家长不能访问成绩录入', r10.code === 403, JSON.stringify(r10));

    const r11 = await api('POST', '/api/homework/7/submit', { as: STUDENT, body: { content: 'x' } });
    check('B11 学生不能提交其他班级的作业', r11.code === 403, JSON.stringify(r11));
    const r12 = await api('GET', '/api/homework/7', { as: PARENT });
    check('B12 家长不能查看其他班级的作业详情', r12.code === 403, JSON.stringify(r12));
    const r13 = await api('POST', '/api/homework', { as: PARENT, body: { title: 'x', content: 'x', classId: 1, subjectId: 1, dueTime: now } });
    check('B13 家长不能布置作业', r13.code === 403, JSON.stringify(r13));

    const r14 = await api('GET', '/api/common/students?classId=3', { as: PARENT });
    check('B14 家长不能查看其他班级的学生名单', r14.code === 403, JSON.stringify(r14));
    const r15 = await api('GET', '/api/common/classes', { as: PARENT });
    check('B15 家长可见班级仅限孩子所在班级', r15.code === 200 && r15.data.length === 1 && r15.data[0].id === 1, JSON.stringify(r15.data));
    const r16 = await api('GET', '/api/common/classes', { as: HT });
    check('B16 教师（t001）可见班级为班主任班级 + 任教班级（共 2 个）', r16.code === 200 && r16.data.length === 2, JSON.stringify(r16.data));
    const r17 = await api('GET', '/api/common/classes', { as: 'admin' });
    check('B17 管理员可见全部 4 个班级', r17.code === 200 && r17.data.length === 4, JSON.stringify(r17.data));

    const r18 = await api('POST', '/api/messages/threads', { as: STUDENT, body: { title: 'x', category: 'CONSULT', content: 'x' } });
    check('B18 学生不能发起家校留言', r18.code === 403, JSON.stringify(r18));
  }

  // =====================================================================
  section('C. 通知发布与阅读追踪');
  // =====================================================================
  let schoolNoticeId;
  {
    const title = `验收-全校通知-${stamp()}`;
    const c = await api('POST', '/api/notices', { as: 'admin', body: {
      title, content: '这是一条用于验收的全校通知。\n第二段。', noticeType: 'SCHOOL', scopeType: 'ALL', isTop: true, publish: true } });
    schoolNoticeId = c.data;
    check('C01 管理员发布全校通知成功', c.code === 200 && schoolNoticeId > 0, JSON.stringify(c));

    const before = await api('GET', '/api/notices/unread-count', { as: STUDENT });
    const inbox = await api('GET', '/api/notices', { as: STUDENT, query: { keyword: title } });
    const item = inbox.data.list.find((n) => n.id === schoolNoticeId);
    check('C02 学生收件箱中出现该通知且状态为未读', inbox.code === 200 && item && item.read === false, JSON.stringify(inbox.data.list));
    check('C03 通知详情返回发布人、发布时间与置顶标记', item && item.publisherName === '刘志强' && item.isTop === 1 && !!item.publishTime, JSON.stringify(item));

    const detail = await api('GET', `/api/notices/${schoolNoticeId}`, { as: STUDENT });
    const after = await api('GET', '/api/notices/unread-count', { as: STUDENT });
    check('C04 学生打开通知后自动记为已读，未读数减 1', detail.code === 200 && detail.data.read === true && after.data.count === before.data.count - 1, `${JSON.stringify(before.data)} -> ${JSON.stringify(after.data)}`);

    const top = await api('GET', '/api/notices', { as: STUDENT, query: { size: 5 } });
    check('C05 置顶通知排在收件箱最前', top.data.list[0].id === schoolNoticeId, JSON.stringify(top.data.list.map((n) => n.title)));

    const stats = await api('GET', `/api/notices/${schoolNoticeId}/read-stats`, { as: 'admin' });
    check('C06 阅读统计：应读人数 > 0，已读人数 ≥ 1，含未读名单', stats.code === 200 && stats.data.recipientCount >= 100 && stats.data.readCount >= 1 && stats.data.unreadUsers.length > 0, JSON.stringify(stats.data).slice(0, 200));
    check('C07 阅读率在 0-100 之间', stats.data.readRate > 0 && stats.data.readRate < 100, String(stats.data.readRate));

    const remind = await api('POST', `/api/notices/${schoolNoticeId}/remind`, { as: 'admin' });
    const parentInbox = await api('GET', '/api/notices', { as: PARENT, query: { keyword: title } });
    const pn = await api('GET', '/api/notifications', { as: PARENT, query: { size: 20 } });
    check('C08 催阅成功，提醒人数等于未读人数', remind.code === 200 && remind.data === stats.data.unreadUsers.length, JSON.stringify(remind));
    check('C09 未读家长收到站内提醒，并能在收件箱看到通知', parentInbox.data.list.some((n) => n.id === schoolNoticeId) && pn.data.list.some((n) => n.notifType === 'NOTICE' && n.title === '通知阅读提醒'), JSON.stringify(pn.data.list.map((n) => n.title)));

    const s2 = await api('GET', '/api/notices', { as: 't010' });   // 高二(1)班班主任
    check('C10 全校通知对其他年级教师同样可见', s2.data.list.some((n) => n.id === schoolNoticeId));

    // 教师班级通知
    const tTitle = `验收-班级通知-${stamp()}`;
    const t1 = await api('POST', '/api/notices', { as: HT, body: { title: tTitle, content: '高一(1)班通知', noticeType: 'CLASS', scopeType: 'CLASS', targetClassId: 1, publish: true } });
    const mine = await api('GET', '/api/notices/mine', { as: HT, query: { keyword: tTitle } });
    check('C11 班主任发布班级通知，“我发布的”中带阅读统计', t1.code === 200 && mine.data.list.length === 1 && mine.data.list[0].recipientCount === 49, JSON.stringify(mine.data.list.map((n) => [n.recipientCount, n.readCount])));
    const in1 = await api('GET', '/api/notices', { as: STUDENT, query: { keyword: tTitle } });
    const in2 = await api('GET', '/api/notices', { as: OTHER_STUDENT, query: { keyword: tTitle } });
    const in3 = await api('GET', '/api/notices', { as: MATH, query: { keyword: tTitle } });  // 李强任教高一(1)班数学
    const in4 = await api('GET', '/api/notices', { as: ENGLISH, query: { keyword: tTitle } });
    check('C12 本班学生收到，其他班学生收不到', in1.data.list.length === 1 && in2.data.list.length === 0, `${in1.data.list.length}/${in2.data.list.length}`);
    check('C13 任教本班的科任教师也能收到班级通知', in3.data.list.length === 1 && in4.data.list.length === 1, `${in3.data.list.length}/${in4.data.list.length}`);

    const w = await api('PUT', `/api/notices/${t1.data}/withdraw`, { as: HT });
    const gone = await api('GET', `/api/notices/${t1.data}`, { as: STUDENT });
    check('C14 撤回后学生无法再查看该通知', w.code === 200 && gone.code === 404, JSON.stringify(gone));

    // 草稿 -> 发布 -> 置顶 -> 删除
    const d = await api('POST', '/api/notices', { as: HT, body: { title: `验收-草稿-${stamp()}`, content: '草稿', noticeType: 'ACTIVITY', scopeType: 'CLASS', targetClassId: 1, publish: false } });
    const draftView = await api('GET', `/api/notices/${d.data}`, { as: STUDENT });
    const pub = await api('PUT', `/api/notices/${d.data}/publish`, { as: HT });
    const pubView = await api('GET', `/api/notices/${d.data}`, { as: STUDENT });
    const topIt = await api('PUT', `/api/notices/${d.data}/top`, { as: HT, query: { top: true } });
    const del = await api('DELETE', `/api/notices/${d.data}`, { as: HT });
    check('C15 草稿对学生不可见，发布后可见', draftView.code === 404 && pub.code === 200 && pubView.code === 200, `${draftView.code}/${pub.code}/${pubView.code}`);
    check('C16 置顶与删除通知成功', topIt.code === 200 && del.code === 200, `${topIt.code}/${del.code}`);

    const e = await api('PUT', `/api/notices/${schoolNoticeId}`, { as: MATH, body: { title: '越权修改', content: 'x', noticeType: 'SCHOOL', scopeType: 'ALL', publish: true } });
    check('C17 教师不能修改他人发布的通知', e.code === 403, JSON.stringify(e));
    const e2 = await api('GET', `/api/notices/${t1.data}/read-stats`, { as: MATH });
    check('C18 教师不能查看他人通知的阅读统计', e2.code === 403, JSON.stringify(e2));
    const bad = await api('POST', '/api/notices', { as: HT, body: { title: 'x', content: 'x', noticeType: 'CLASS', scopeType: 'CLASS', publish: true } });
    check('C19 班级通知未选择班级返回 400', bad.code === 400, JSON.stringify(bad));
  }

  // =====================================================================
  section('D. 学业成绩');
  // =====================================================================
  {
    const exams = await api('GET', '/api/scores/my-exams', { as: STUDENT });
    check('D01 学生历次成绩：高一已发布考试共 2 次（十月月考、期中）', exams.code === 200 && exams.data.length === 2, JSON.stringify(exams.data?.map((e) => e.exam.examName)));
    const mid = exams.data.find((e) => e.exam.examName === '期中考试');
    check('D02 每次成绩包含 9 个科目的得分、班级/年级排名及平均分', mid && mid.subjects.length === 9 && mid.subjects.every((s) => s.score !== null && s.scoreRate > 0 && s.classRank > 0 && s.gradeRank > 0 && s.classAvg > 0 && s.gradeAvg > 0), JSON.stringify(mid?.subjects?.slice(0, 2)));
    check('D03 总分 = 各科之和，年级排名在有效范围内', mid && Number(mid.totalScore) === mid.subjects.reduce((a, s) => a + Number(s.score), 0) && mid.gradeRank >= 1 && mid.gradeRank <= mid.gradeSize, JSON.stringify({ total: mid?.totalScore, rank: mid?.gradeRank, size: mid?.gradeSize }));
    check('D04 日期字段统一为 yyyy-MM-dd HH:mm:ss 格式', /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/.test(mid.exam.createdTime), mid.exam.createdTime);

    const one = await api('GET', '/api/scores/my', { as: STUDENT, query: { examId: 2 } });
    check('D05 查看指定考试完整成绩（班级 20 人、年级 60 人）', one.code === 200 && one.data.exam.id === 2 && one.data.classSize === 20 && one.data.gradeSize === 60, JSON.stringify({ cls: one.data?.classSize, grade: one.data?.gradeSize }));

    const unpub = await api('GET', '/api/scores/my', { as: STUDENT, query: { examId: 3 } });
    check('D06 未发布的考试学生无法查看成绩', unpub.code !== 200 && /尚未发布/.test(unpub.message), JSON.stringify(unpub));

    const trend = await api('GET', '/api/scores/trend', { as: PARENT });
    check('D07 家长查看孩子成绩趋势：2 个数据点，含总分、排名、班级平均', trend.code === 200 && trend.data.length === 2 && trend.data.every((t) => t.totalScore > 0 && t.gradeRank > 0 && t.classAvgTotal > 0), JSON.stringify(trend.data));
    const trend2 = await api('GET', '/api/scores/trend', { as: PARENT, query: { subjectId: 2 } });
    check('D08 单科趋势返回该科每次考试的得分与排名', trend2.code === 200 && trend2.data.every((t) => t.subjectScore > 0 && t.subjectClassRank > 0), JSON.stringify(trend2.data));

    const report = await api('GET', '/api/scores/report', { as: PARENT, query: { examId: 2 } });
    check('D09 学情报告自动生成文字结论（≥ 3 段）', report.code === 200 && report.data.paragraphs.length >= 3, JSON.stringify(report.data?.paragraphs));
    check('D10 学情报告含成绩等级、与上次考试的排名变化', !!report.data.level && report.data.rankChange !== null && report.data.previousExamName === '十月月考', JSON.stringify({ level: report.data?.level, change: report.data?.rankChange, prev: report.data?.previousExamName }));
    check('D11 学情报告给出优势/待提升学科与建议', Array.isArray(report.data.strengths) && Array.isArray(report.data.weaknesses) && report.data.suggestions.length > 0, JSON.stringify(report.data?.suggestions));

    const absent = await api('GET', '/api/scores/my', { as: 's20260208', query: { examId: 1 } });
    const chem = absent.data?.subjects.find((s) => s.subjectName === '化学');
    check('D12 缺考科目标记为缺考且不计入总分', absent.code === 200 && chem.absent === true && chem.score === null && absent.data.subjectCount === 8, JSON.stringify(chem));

    // ---------- 成绩录入（十二月月考，录入中） ----------
    const entry = await api('GET', '/api/scores/entry', { as: MATH, query: { examId: 3, classId: 1, subjectId: 2 } });
    check('D13 任课教师进入录入页：20 名学生，成绩为空', entry.code === 200 && entry.data.length === 20 && entry.data.every((s) => s.score === null), JSON.stringify(entry.data?.slice(0, 2)));

    const items = entry.data.map((s, i) => ({ studentId: s.studentId, score: 150 - i * 3 }));
    const save = await api('POST', '/api/scores/batch', { as: MATH, body: { examId: 3, classId: 1, subjectId: 2, items } });
    const entry2 = await api('GET', '/api/scores/entry', { as: MATH, query: { examId: 3, classId: 1, subjectId: 2 } });
    check('D14 批量录入 20 名学生的数学成绩成功', save.code === 200 && save.data === 20 && entry2.data.every((s) => s.score !== null), JSON.stringify(save));

    const over = await api('POST', '/api/scores/batch', { as: MATH, body: { examId: 3, classId: 1, subjectId: 2, items: [{ studentId: 101, score: 151 }] } });
    check('D15 成绩超过满分被拒绝', over.code === 400 && /0 到 150/.test(over.message), JSON.stringify(over));
    const neg = await api('POST', '/api/scores/batch', { as: MATH, body: { examId: 3, classId: 1, subjectId: 2, items: [{ studentId: 101, score: -1 }] } });
    check('D16 负分被拒绝', neg.code === 400, JSON.stringify(neg));
    const outsider = await api('POST', '/api/scores/batch', { as: MATH, body: { examId: 3, classId: 1, subjectId: 2, items: [{ studentId: 125, score: 100 }] } });
    check('D17 不能给其他班级学生录入成绩', outsider.code === 400, JSON.stringify(outsider));

    // Excel 模板下载 -> 原样导入
    const tpl = await api('GET', '/api/scores/import-template', { as: MATH, query: { examId: 3, classId: 1, subjectId: 2 }, raw: true });
    check('D18 下载成绩录入模板（预填学生名单）为有效 xlsx', tpl.status === 200 && isXlsx(tpl.buffer), `${tpl.status} ${tpl.buffer.length}B`);
    const form = new FormData();
    form.append('file', new Blob([tpl.buffer], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' }), 'scores.xlsx');
    const imp = await api('POST', '/api/scores/import', { as: MATH, query: { examId: 3, classId: 1, subjectId: 2 }, form });
    check('D19 Excel 导入成绩：20 行全部成功', imp.code === 200 && imp.data.total === 20 && imp.data.success === 20 && imp.data.fail === 0, JSON.stringify(imp.data));

    // 给另外两个班也录入，便于验证排名
    for (const [cls, tid] of [[2, MATH], [3, ENGLISH]]) {
      const subjectId = tid === MATH ? 2 : 3;
      const en = await api('GET', '/api/scores/entry', { as: tid, query: { examId: 3, classId: cls, subjectId } });
      await api('POST', '/api/scores/batch', { as: tid, body: { examId: 3, classId: cls, subjectId, items: en.data.map((s, i) => ({ studentId: s.studentId, score: 100 - i })) } });
    }
    const class3math = await api('GET', '/api/scores/entry', { as: MATH, query: { examId: 3, classId: 3, subjectId: 2 } });
    await api('POST', '/api/scores/batch', { as: MATH, body: { examId: 3, classId: 3, subjectId: 2, items: class3math.data.map((s, i) => ({ studentId: s.studentId, score: 95 - i * 2 })) } });

    const locked = await api('POST', '/api/scores/batch', { as: MATH, body: { examId: 2, classId: 1, subjectId: 2, items: [{ studentId: 101, score: 150 }] } });
    check('D20 已发布的考试教师不能修改成绩', locked.code !== 200 && /已发布/.test(locked.message), JSON.stringify(locked));

    // ---------- 发布 ----------
    const pub = await api('PUT', '/api/exams/3/publish', { as: 'admin' });
    const exams2 = await api('GET', '/api/scores/my-exams', { as: STUDENT });
    check('D21 管理员发布考试后，学生历次成绩变为 3 次', pub.code === 200 && exams2.data.length === 3, JSON.stringify(exams2.data?.map((e) => e.exam.examName)));
    const dec = exams2.data.find((e) => e.exam.id === 3);
    check('D22 发布后自动计算总分及班级/年级排名', dec && dec.subjects.find((s) => s.subjectName === '数学').classRank >= 1 && dec.gradeRank >= 1 && dec.gradeRank <= 60, JSON.stringify(dec));
    const first = await api('GET', '/api/scores/my', { as: STUDENT, query: { examId: 3 } });
    check('D23 班级第 1 名（150 分）的数学班级排名为 1', first.data.subjects.find((s) => s.subjectName === '数学').classRank === 1, JSON.stringify(first.data.subjects[1]));
    const notif = await api('GET', '/api/notifications', { as: PARENT, query: { size: 5 } });
    check('D24 发布后家长收到“考试成绩发布”通知', notif.data.list.some((n) => n.notifType === 'SCORE' && n.title === '考试成绩发布'), JSON.stringify(notif.data.list.map((n) => n.title)));

    const un = await api('PUT', '/api/exams/3/unpublish', { as: 'admin' });
    const gone = await api('GET', '/api/scores/my', { as: STUDENT, query: { examId: 3 } });
    const pub2 = await api('PUT', '/api/exams/3/publish', { as: 'admin' });
    check('D25 撤销发布后学生不可见，可再次发布', un.code === 200 && gone.code !== 200 && pub2.code === 200, `${un.code}/${gone.code}/${pub2.code}`);
    const who = await api('PUT', '/api/exams/2/publish', { as: HT });
    check('D26 教师不能发布考试', who.code === 403, JSON.stringify(who));

    // ---------- 统计分析 ----------
    const ana = await api('GET', '/api/scores/analysis', { as: HT, query: { examId: 2, classId: 1 } });
    const a = ana.data;
    const distSum = a?.distribution.reduce((s, b) => s + b.count, 0);
    const levelSum = a?.levelDistribution.reduce((s, b) => s + b.count, 0);
    check('D27 班级成绩分析：9 科统计（平均分、最高、最低、及格率、优秀率）', ana.code === 200 && a.subjects.length === 9 && a.subjects.every((s) => s.avg > 0 && s.max >= s.min && s.passRate >= 0 && s.excellentRate >= 0 && s.avgRankInGrade >= 1), JSON.stringify(a?.subjects?.[0]));
    check('D28 总分分布、等级分布人数之和 = 班级人数', a && a.studentCount === 20 && distSum === 20 && levelSum === 20, JSON.stringify({ n: a?.studentCount, distSum, levelSum }));
    check('D29 排行榜 ≤ 10 人且按年级排名升序', a.topStudents.length === 10 && a.topStudents.every((s, i, arr) => i === 0 || s.gradeRank >= arr[i - 1].gradeRank), JSON.stringify(a.topStudents.map((s) => s.gradeRank)));
    check('D30 班级平均总分在年级的名次（1-3）', a.classAvgRank >= 1 && a.classAvgRank <= 3 && a.classCountInGrade === 3, JSON.stringify([a.classAvgRank, a.gradeAvgTotal]));

    const cmp = await api('GET', '/api/scores/class-compare', { as: MATH, query: { examId: 2 } });
    check('D31 年级各班平均分对比：3 个班，名次为 1-3 且包含各科平均分', cmp.code === 200 && cmp.data.length === 3 && cmp.data.map((c) => c.rank).join('') === '123' && Object.keys(cmp.data[0].subjectAvgs).length === 9, JSON.stringify(cmp.data.map((c) => [c.className, c.rank, c.avgTotal])));
    const cmp2 = await api('GET', '/api/scores/class-compare', { as: PARENT, query: { examId: 2 } });
    check('D32 家长不能查看年级各班对比', cmp2.code === 403, JSON.stringify(cmp2));

    const list = await api('GET', '/api/scores/list', { as: HT, query: { examId: 2, classId: 1, page: 1, size: 50 } });
    const search = await api('GET', '/api/scores/list', { as: HT, query: { examId: 2, classId: 1, keyword: '余明轩' } });
    check('D33 班级成绩表：共 20 人，可按姓名搜索', list.data.total === 20 && search.data.total === 1 && search.data.list[0].studentName === '余明轩', JSON.stringify([list.data.total, search.data.list]));

    const xlsx = await api('GET', '/api/scores/export', { as: HT, query: { examId: 2, classId: 1 }, raw: true });
    check('D34 导出班级成绩 Excel', xlsx.status === 200 && isXlsx(xlsx.buffer), `${xlsx.status} ${xlsx.buffer.length}B`);

    const rep2 = await api('GET', '/api/scores/report', { as: HT, query: { examId: 2, studentId: 101 } });
    const rep3 = await api('GET', '/api/scores/report', { as: 't010', query: { examId: 2, studentId: 101 } });
    check('D35 任课教师可查看任课班级学生的学情报告，不能查看非任教班级学生', rep2.code === 200 && rep3.code === 403, `${rep2.code}/${rep3.code}`);
  }

  // =====================================================================
  section('E. 作业推送');
  // =====================================================================
  {
    const title = `验收-作业-${stamp()}`;
    const due = fmt(later(24));
    const create = await api('POST', '/api/homework', { as: HT, body: { title, content: '完成课本习题', homeworkType: 'DAILY', classId: 1, subjectId: 1, dueTime: due, requireUpload: true, publish: true } });
    const hwId = create.data;
    check('E01 教师布置作业成功', create.code === 200 && hwId > 0, JSON.stringify(create));

    const sn = await api('GET', '/api/notifications', { as: STUDENT, query: { size: 5 } });
    const pn = await api('GET', '/api/notifications', { as: PARENT, query: { size: 5 } });
    check('E02 布置后学生与家长均收到“新作业”通知', sn.data.list.some((n) => n.notifType === 'HOMEWORK' && n.title.includes(title)) && pn.data.list.some((n) => n.notifType === 'HOMEWORK' && n.title.includes(title)), JSON.stringify(sn.data.list.map((n) => n.title)));

    const list = await api('GET', '/api/homework', { as: STUDENT, query: { keyword: title } });
    const h = list.data.list[0];
    check('E03 学生作业列表显示新作业：未提交、可提交、截止时间正确', h && h.myStatus === 'NOT_SUBMITTED' && h.canSubmit === true && h.dueTime === due && h.requireUpload === true, JSON.stringify(h));

    const noFile = await api('POST', `/api/homework/${hwId}/submit`, { as: STUDENT, body: { content: '只写了文字没传附件' } });
    check('E04 要求上传附件的作业，仅填文字不能提交', noFile.code === 400 && /上传附件/.test(noFile.message), JSON.stringify(noFile));

    const file = await uploadText(STUDENT, '我的作业.txt');
    const sub = await api('POST', `/api/homework/${hwId}/submit`, { as: STUDENT, body: { content: '已完成全部习题。', attachments: [file] } });
    const list2 = await api('GET', '/api/homework', { as: STUDENT, query: { keyword: title } });
    check('E05 学生提交作业（文字 + 附件）成功，状态变为已提交', sub.code === 200 && list2.data.list[0].myStatus === 'SUBMITTED' && list2.data.list[0].mySubmission.attachments.length === 1, JSON.stringify(list2.data.list[0]?.mySubmission));

    const plist = await api('GET', '/api/homework', { as: PARENT, query: { keyword: title } });
    check('E06 家长可查看孩子的作业提交情况', plist.data.list[0].myStatus === 'SUBMITTED' && plist.data.list[0].mySubmission.content === '已完成全部习题。', JSON.stringify(plist.data.list[0]));

    const resub = await api('POST', `/api/homework/${hwId}/submit`, { as: STUDENT, body: { content: '订正后的答案。', attachments: [file] } });
    const resubList = await api('GET', '/api/homework', { as: STUDENT, query: { keyword: title } });
    check('E07 批改前可重新提交覆盖原提交', resub.code === 200 && resubList.data.list[0].mySubmission.content === '订正后的答案。', JSON.stringify(resubList.data.list[0]?.mySubmission));

    const tn = await api('GET', '/api/notifications', { as: HT, query: { size: 5 } });
    check('E08 学生提交后教师收到提醒', tn.data.list.some((n) => n.title === '学生提交作业' && n.content.includes(title)), JSON.stringify(tn.data.list.map((n) => n.title)));

    const subs = await api('GET', `/api/homework/${hwId}/submissions`, { as: HT });
    const mine = subs.data.list.find((s) => s.studentId === 101);
    check('E09 教师查看全班提交情况：含 101 的提交，其余 19 人显示未提交', subs.code === 200 && subs.data.list.length === 20 && mine.reviewStatus === 'SUBMITTED' && subs.data.list.filter((s) => s.reviewStatus === 'ABSENT').length === 19, JSON.stringify(subs.data?.homework?.submittedCount));
    check('E10 作业统计：已提交 1、未提交 19、待批改 1', subs.data.homework.submittedCount === 1 && subs.data.homework.unsubmittedCount === 19 && subs.data.homework.pendingReviewCount === 1, JSON.stringify(subs.data?.homework));

    const forbiddenReview = await api('PUT', `/api/homework/submissions/${mine.id}/review`, { as: PHYSICS, body: { gradeLevel: 'A' } });
    check('E11 非该作业任课教师不能批改', forbiddenReview.code === 403, JSON.stringify(forbiddenReview));
    const badLevel = await api('PUT', `/api/homework/submissions/${mine.id}/review`, { as: HT, body: { gradeLevel: 'X' } });
    check('E12 非法等级被拒绝', badLevel.code === 400, JSON.stringify(badLevel));

    const review = await api('PUT', `/api/homework/submissions/${mine.id}/review`, { as: HT, body: { gradeLevel: 'A', teacherComment: '完成得非常出色！' } });
    const after = await api('GET', '/api/homework', { as: STUDENT, query: { keyword: title } });
    const afterP = await api('GET', '/api/homework', { as: PARENT, query: { keyword: title } });
    check('E13 教师批改后学生端显示已批改、等级 A 与评语', review.code === 200 && after.data.list[0].myStatus === 'REVIEWED' && after.data.list[0].mySubmission.gradeLevel === 'A' && after.data.list[0].mySubmission.teacherComment === '完成得非常出色！', JSON.stringify(after.data.list[0]?.mySubmission));
    check('E14 家长端同步看到批改结果', afterP.data.list[0].myStatus === 'REVIEWED' && afterP.data.list[0].mySubmission.reviewerName === '王丽', JSON.stringify(afterP.data.list[0]?.mySubmission));
    const rn = await api('GET', '/api/notifications', { as: PARENT, query: { size: 5 } });
    check('E15 批改后家长收到“作业批改结果”通知', rn.data.list.some((n) => n.title === '作业批改结果'), JSON.stringify(rn.data.list.map((n) => n.title)));

    const again = await api('POST', `/api/homework/${hwId}/submit`, { as: STUDENT, body: { content: '再交一次', attachments: [file] } });
    check('E16 已批改的作业不能重复提交', again.code !== 200 && /批改/.test(again.message), JSON.stringify(again));

    const urgeDone = await api('POST', `/api/homework/${hwId}/urge`, { as: PARENT });
    check('E17 孩子已提交时无需督促', urgeDone.code !== 200 && /已提交/.test(urgeDone.message), JSON.stringify(urgeDone));

    const hw2 = await api('POST', '/api/homework', { as: MATH, body: { title: `验收-数学作业-${stamp()}`, content: '数列练习', classId: 1, subjectId: 2, dueTime: fmt(later(48)) } });
    const urge = await api('POST', `/api/homework/${hw2.data}/urge`, { as: PARENT });
    const un = await api('GET', '/api/notifications', { as: STUDENT, query: { size: 5 } });
    check('E18 家长督促未提交的作业，孩子收到“家长督促”提醒', urge.code === 200 && un.data.list.some((n) => n.title === '家长督促'), JSON.stringify(un.data.list.map((n) => n.title)));
    const urgeT = await api('POST', `/api/homework/${hw2.data}/urge`, { as: HT });
    check('E19 只有家长可以发起督促', urgeT.code === 403, JSON.stringify(urgeT));

    const upd = await api('PUT', `/api/homework/${hw2.data}`, { as: MATH, body: { title: '验收-数学作业（已修改）', content: '数列练习（已更新）', classId: 1, subjectId: 2, dueTime: fmt(later(72)) } });
    const got = await api('GET', `/api/homework/${hw2.data}`, { as: MATH });
    check('E20 教师修改作业成功', upd.code === 200 && got.data.title === '验收-数学作业（已修改）', JSON.stringify(got.data?.title));

    const delHas = await api('DELETE', `/api/homework/${hwId}`, { as: HT });
    const delOk = await api('DELETE', `/api/homework/${hw2.data}`, { as: MATH });
    check('E21 有提交记录的作业不能删除，无提交的可删除', delHas.code !== 200 && delOk.code === 200, `${delHas.code}/${delOk.code}`);
    const editOther = await api('PUT', `/api/homework/${hwId}`, { as: MATH, body: { title: 'x', content: 'x', classId: 1, subjectId: 1, dueTime: fmt(later(24)) } });
    check('E22 教师不能修改他人布置的作业', editOther.code === 403, JSON.stringify(editOther));
    const past = await api('POST', '/api/homework', { as: HT, body: { title: 'x', content: 'x', classId: 1, subjectId: 1, dueTime: fmt(new Date(Date.now() - 3600 * 1000)) } });
    check('E23 截止时间早于当前时间被拒绝', past.code === 400, JSON.stringify(past));

    const old = await api('GET', '/api/homework', { as: STUDENT, query: { size: 50 } });
    const old1 = old.data.list.find((x) => x.id === 1);
    check('E24 已过补交期的历史作业状态为已结束且不可提交（演示数据）', old1 && old1.status === 'FINISHED' && old1.canSubmit === false && ['REVIEWED', 'NOT_SUBMITTED', 'SUBMITTED', 'LATE'].includes(old1.myStatus), JSON.stringify(old1 && [old1.status, old1.myStatus, old1.canSubmit]));
    const lateTry = await api('POST', '/api/homework/1/submit', { as: 's20260103', body: { content: '补交' } });
    check('E25 已结束的作业提交被拒绝', lateTry.code !== 200 && /已结束/.test(lateTry.message), JSON.stringify(lateTry));
  }

  // =====================================================================
  section('F. 请假审批');
  // =====================================================================
  {
    const start = fmt(later(24)).slice(0, 10) + ' 08:00:00';
    const end = fmt(later(24)).slice(0, 10) + ' 18:00:00';
    const apply = await api('POST', '/api/leaves', { as: STUDENT, body: { leaveType: 'SICK', startTime: start, endTime: end, reason: '发烧，医嘱居家观察一天。', attachments: [] } });
    const lv = apply.data;
    check('F01 学生提交请假申请：生成单号，状态为待班主任审批', apply.code === 200 && /^QJ\d{12}$/.test(lv.leaveNo) && lv.status === 'PENDING_TEACHER', JSON.stringify(lv));
    check('F02 申请时自动写入“提交”流程记录，时长计算正确（10 小时）', lv.approvals.length === 1 && lv.approvals[0].action === 'SUBMIT' && Number(lv.durationHours) === 10 && lv.durationText === '10小时', JSON.stringify(lv?.approvals));
    check('F03 学生发起的请假需家长确认知晓', lv.needParentAck === true, JSON.stringify(lv?.needParentAck));

    const tn = await api('GET', '/api/notifications', { as: HT, query: { size: 5 } });
    const pn = await api('GET', '/api/notifications', { as: PARENT, query: { size: 5 } });
    check('F04 班主任收到待审批提醒，家长收到待确认提醒', tn.data.list.some((n) => n.title === '待审批的请假申请') && pn.data.list.some((n) => n.title === '孩子请假待确认'), JSON.stringify([tn.data.list[0]?.title, pn.data.list[0]?.title]));

    const ack = await api('POST', `/api/leaves/${lv.id}/ack`, { as: PARENT });
    const d1 = await api('GET', `/api/leaves/${lv.id}`, { as: PARENT });
    check('F05 家长确认知晓后状态更新', ack.code === 200 && d1.data.needParentAck === false && !!d1.data.parentAckTime, JSON.stringify(d1.data?.needParentAck));
    const ackT = await api('POST', `/api/leaves/${lv.id}/ack`, { as: HT });
    check('F06 教师不能代替家长确认', ackT.code === 403, JSON.stringify(ackT));

    const wrong = await api('POST', `/api/leaves/${lv.id}/approve`, { as: MATH, body: { comment: '' } });
    check('F07 非该班班主任不能审批', wrong.code === 403, JSON.stringify(wrong));
    const ap = await api('POST', `/api/leaves/${lv.id}/approve`, { as: HT, body: { comment: '同意，注意休息。' } });
    const d2 = await api('GET', `/api/leaves/${lv.id}`, { as: STUDENT });
    check('F08 班主任同意后状态为已通过，流程记录为“提交→班主任同意”', ap.code === 200 && d2.data.status === 'APPROVED' && d2.data.approvals.map((x) => x.action).join(',') === 'SUBMIT,APPROVE' && d2.data.approvals[1].approverName === '王丽', JSON.stringify(d2.data?.approvals));
    const an = await api('GET', '/api/notifications', { as: PARENT, query: { size: 3 } });
    check('F09 审批通过后家长收到结果通知', an.data.list.some((n) => n.title === '请假申请已通过'), JSON.stringify(an.data.list.map((n) => n.title)));
    const again = await api('POST', `/api/leaves/${lv.id}/approve`, { as: HT, body: { comment: '' } });
    check('F10 已审批的申请不能重复审批', again.code !== 200 && /已处理/.test(again.message), JSON.stringify(again));

    // 长期请假：班主任 -> 学校
    const long = await api('POST', '/api/leaves', { as: STUDENT, body: { leaveType: 'PERSONAL', startTime: fmt(later(48)).slice(0, 10) + ' 08:00:00', endTime: fmt(later(7 * 24)).slice(0, 10) + ' 18:00:00', reason: '随队参加省级比赛，需请假一周。' } });
    const a1 = await api('POST', `/api/leaves/${long.data.id}/approve`, { as: HT, body: { comment: '情况属实。' } });
    const s1 = await api('GET', `/api/leaves/${long.data.id}`, { as: 'admin' });
    check('F11 超过 72 小时的请假：班主任同意后转“待学校审批”', long.code === 200 && a1.code === 200 && s1.data.status === 'PENDING_SCHOOL', JSON.stringify(s1.data?.status));
    const an2 = await api('GET', '/api/notifications', { as: 'admin', query: { size: 3 } });
    check('F12 学校管理员收到长期请假待审批提醒', an2.data.list.some((n) => n.title === '长期请假待学校审批'), JSON.stringify(an2.data.list.map((n) => n.title)));
    const notAdmin = await api('POST', `/api/leaves/${long.data.id}/approve`, { as: HT, body: { comment: '' } });
    check('F13 学校审批环节班主任无权审批', notAdmin.code === 403, JSON.stringify(notAdmin));
    const a2 = await api('POST', `/api/leaves/${long.data.id}/approve`, { as: 'admin', body: { comment: '已核实，同意。' } });
    const s2 = await api('GET', `/api/leaves/${long.data.id}`, { as: STUDENT });
    check('F14 学校同意后通过，流程为“提交→班主任同意→学校同意”', a2.code === 200 && s2.data.status === 'APPROVED' && s2.data.approvals.map((x) => x.action).join(',') === 'SUBMIT,APPROVE,APPROVE' && s2.data.approvals[2].approverName === '刘志强', JSON.stringify(s2.data?.approvals));

    // 家长发起 -> 驳回
    const pv = await api('POST', '/api/leaves', { as: PARENT, body: { leaveType: 'PERSONAL', startTime: start, endTime: end, reason: '家中临时有事。' } });
    const noComment = await api('POST', `/api/leaves/${pv.data.id}/reject`, { as: HT, body: { comment: '' } });
    const rj = await api('POST', `/api/leaves/${pv.data.id}/reject`, { as: HT, body: { comment: '请补充证明材料。' } });
    const rjd = await api('GET', `/api/leaves/${pv.data.id}`, { as: PARENT });
    check('F15 家长发起的请假申请人为家长，无需家长确认', pv.code === 200 && pv.data.applicantRole === 'PARENT' && pv.data.needParentAck === false, JSON.stringify(pv.data?.applicantRole));
    check('F16 驳回时必须填写意见；驳回后状态为已驳回', noComment.code === 400 && rj.code === 200 && rjd.data.status === 'REJECTED' && rjd.data.statusText === '已驳回', `${noComment.code}/${rj.code}/${rjd.data?.status}`);

    // 撤回
    const wv = await api('POST', '/api/leaves', { as: STUDENT, body: { leaveType: 'OTHER', startTime: start, endTime: end, reason: '参加校外活动。' } });
    const wd = await api('PUT', `/api/leaves/${wv.data.id}/withdraw`, { as: STUDENT });
    const wdd = await api('GET', `/api/leaves/${wv.data.id}`, { as: STUDENT });
    check('F17 审批完成前申请人可撤回，流程记录含“撤回”', wd.code === 200 && wdd.data.status === 'WITHDRAWN' && wdd.data.approvals.map((x) => x.action).join(',') === 'SUBMIT,WITHDRAW', JSON.stringify(wdd.data?.approvals));
    const otherWithdraw = await api('PUT', `/api/leaves/${lv.id}/withdraw`, { as: 's20260102' });
    check('F18 其他人不能撤回别人的申请', otherWithdraw.code === 403, JSON.stringify(otherWithdraw));

    const v1 = await api('POST', '/api/leaves', { as: STUDENT, body: { leaveType: 'SICK', startTime: end, endTime: start, reason: 'x' } });
    const v2 = await api('POST', '/api/leaves', { as: STUDENT, body: { leaveType: 'SICK', startTime: fmt(new Date(Date.now() - 48 * 3600 * 1000)), endTime: fmt(new Date(Date.now() - 24 * 3600 * 1000)), reason: 'x' } });
    const v3 = await api('POST', '/api/leaves', { as: HT, body: { leaveType: 'SICK', startTime: start, endTime: end, reason: 'x' } });
    check('F19 校验：结束早于开始、结束时间已过、教师发起均被拒绝', v1.code === 400 && v2.code === 400 && v3.code === 403, `${v1.code}/${v2.code}/${v3.code}`);

    const stats = await api('GET', '/api/leaves/stats', { as: HT });
    const st = stats.data;
    check('F20 请假统计：各状态数量与类型分布（班主任视角）', stats.code === 200 && st.pendingTeacher + st.pendingSchool + st.approved + st.rejected + st.withdrawn > 0 && Object.keys(st.byType).length === 3, JSON.stringify(st));
    const page = await api('GET', '/api/leaves', { as: PARENT, query: { size: 50 } });
    check('F21 家长只能看到自己孩子的请假记录', page.data.list.length > 0 && page.data.list.every((x) => x.studentId === 101), JSON.stringify(page.data.list.map((x) => x.studentId)));
    const xlsx = await api('GET', '/api/leaves/export', { as: HT, raw: true, query: {} });
    check('F22 导出请假记录 Excel', xlsx.status === 200 && isXlsx(xlsx.buffer), `${xlsx.status} ${xlsx.buffer.length}B`);
  }

  // =====================================================================
  section('G. 成长档案');
  // =====================================================================
  {
    const before = await api('GET', '/api/growth/overview', { as: PARENT });
    const today = fmt(new Date()).slice(0, 10);
    const rec = await api('POST', '/api/growth/records', { as: HT, body: { studentId: 101, category: 'HONOR', title: `验收-获奖记录-${stamp()}`, content: '荣获校级“学习之星”称号。', recordDate: today, attachments: [] } });
    const after = await api('GET', '/api/growth/overview', { as: PARENT });
    const honor = after.data.categoryCounts.find((c) => c.label === '获奖荣誉');
    check('G01 教师为学生添加成长记录', rec.code === 200 && rec.data > 0, JSON.stringify(rec));
    check('G02 家长总览中记录总数 +1，获奖荣誉维度计数 +1，最近记录含新记录', after.data.totalRecords === before.data.totalRecords + 1 && honor.count >= 1 && after.data.latestRecords[0].id === rec.data, JSON.stringify({ b: before.data.totalRecords, a: after.data.totalRecords }));
    check('G03 六个维度均返回计数', after.data.categoryCounts.length === 6 && after.data.categoryCounts.map((c) => c.label).join('') === '思想品德学业水平身心健康艺术素养社会实践获奖荣誉', JSON.stringify(after.data.categoryCounts));
    const gn = await api('GET', '/api/notifications', { as: PARENT, query: { size: 3 } });
    check('G04 添加记录后家长收到“成长档案更新”通知', gn.data.list.some((n) => n.title === '成长档案更新'), JSON.stringify(gn.data.list.map((n) => n.title)));

    const noAccess = await api('POST', '/api/growth/records', { as: 't010', body: { studentId: 101, category: 'MORAL', title: 'x', content: 'x', recordDate: today } });
    check('G05 非任教班级的教师不能为学生添加记录', noAccess.code === 403, JSON.stringify(noAccess));

    const upd = await api('PUT', `/api/growth/records/${rec.data}`, { as: HT, body: { studentId: 101, category: 'HONOR', title: '验收-获奖记录（已修改）', content: '荣获市级三好学生。', recordDate: today } });
    const got = await api('GET', `/api/growth/records/${rec.data}`, { as: PARENT });
    check('G06 记录人可修改自己录入的记录', upd.code === 200 && got.data.title === '验收-获奖记录（已修改）', JSON.stringify(got.data?.title));
    const editOther = await api('PUT', `/api/growth/records/${rec.data}`, { as: MATH, body: { studentId: 101, category: 'HONOR', title: '篡改', content: 'x', recordDate: today } });
    check('G07 其他教师不能修改他人录入的记录', editOther.code === 403, JSON.stringify(editOther));

    const list = await api('GET', '/api/growth/records', { as: PARENT, query: { category: 'HONOR', size: 50 } });
    check('G08 家长按维度筛选成长记录，且只含自己孩子', list.code === 200 && list.data.list.length > 0 && list.data.list.every((r) => r.studentId === 101 && r.category === 'HONOR'), JSON.stringify(list.data.total));

    // 学期评语
    const draft = await api('POST', '/api/growth/comments', { as: HT, body: { studentId: 101, termId: 2, content: '该生本学期表现优秀。', publish: false } });
    const o1 = await api('GET', '/api/growth/overview', { as: PARENT });
    const pub = await api('PUT', `/api/growth/comments/${draft.data}/publish`, { as: HT });
    const o2 = await api('GET', '/api/growth/overview', { as: PARENT });
    check('G09 班主任撰写学期评语草稿，家长不可见', draft.code === 200 && o1.data.comments.every((c) => c.id !== draft.data), JSON.stringify(o1.data?.comments?.map((c) => c.id)));
    check('G10 发布评语后家长可见', pub.code === 200 && o2.data.comments.some((c) => c.id === draft.data && c.status === 'PUBLISHED' && c.teacherName === '王丽'), JSON.stringify(o2.data?.comments?.map((c) => [c.id, c.status])));
    const cn = await api('GET', '/api/notifications', { as: PARENT, query: { size: 3 } });
    check('G11 评语发布后家长收到通知', cn.data.list.some((n) => n.title === '学期评语发布'), JSON.stringify(cn.data.list.map((n) => n.title)));
    const notHT = await api('POST', '/api/growth/comments', { as: MATH, body: { studentId: 101, termId: 2, content: 'x' } });
    check('G12 非班主任不能撰写学期评语', notHT.code === 403, JSON.stringify(notHT));

    const del = await api('DELETE', `/api/growth/records/${rec.data}`, { as: HT });
    const o3 = await api('GET', '/api/growth/overview', { as: PARENT });
    check('G13 删除成长记录后总数恢复', del.code === 200 && o3.data.totalRecords === before.data.totalRecords, JSON.stringify(o3.data.totalRecords));
  }

  // =====================================================================
  section('H. 互动留言');
  // =====================================================================
  {
    const u0 = await api('GET', '/api/messages/unread-count', { as: HT });
    const title = `验收-留言-${stamp()}`;
    const th = await api('POST', '/api/messages/threads', { as: PARENT, body: { title, category: 'CONSULT', content: '王老师您好，想了解一下孩子最近在学校的表现。' } });
    const u1 = await api('GET', '/api/messages/unread-count', { as: HT });
    check('H01 家长发起留言，默认对接班主任', th.code === 200 && th.data > 0, JSON.stringify(th));
    const tl = await api('GET', '/api/messages/threads', { as: HT, query: { keyword: title } });
    check('H02 教师端出现该留言，未读数 +1，发起人为家长', tl.data.list.length === 1 && tl.data.list[0].creatorRole === 'PARENT' && u1.data.count === u0.data.count + 1, JSON.stringify(tl.data.list));
    const tn = await api('GET', '/api/notifications', { as: HT, query: { size: 3 } });
    check('H03 教师收到“收到新留言”通知', tn.data.list.some((n) => n.title === '收到新留言'), JSON.stringify(tn.data.list.map((n) => n.title)));

    const d0 = await api('GET', `/api/messages/threads/${th.data}`, { as: HT });
    const u2 = await api('GET', '/api/messages/unread-count', { as: HT });
    check('H04 教师打开留言看到全部内容，未读数清零', d0.code === 200 && d0.data.replies.length === 1 && d0.data.replies[0].senderRole === 'PARENT' && u2.data.count === u0.data.count, JSON.stringify(d0.data?.replies));
    check('H05 留言显示对方姓名与关联学生', d0.data.thread.counterpartName === '余军' && d0.data.thread.studentName === '余明轩' && d0.data.thread.className === '高一(1)班', JSON.stringify(d0.data?.thread));

    const rp = await api('POST', `/api/messages/threads/${th.data}/replies`, { as: HT, body: { content: '您好！孩子最近表现很好，课堂上很积极。' } });
    const pl = await api('GET', '/api/messages/threads', { as: PARENT, query: { keyword: title } });
    const pnn = await api('GET', '/api/notifications', { as: PARENT, query: { size: 3 } });
    check('H06 教师回复后：主题状态为已回复，家长未读 1 条', rp.code === 200 && pl.data.list[0].status === 'REPLIED' && pl.data.list[0].unread === 1, JSON.stringify(pl.data.list[0]));
    check('H07 家长收到“留言有新回复”通知', pnn.data.list.some((n) => n.title === '留言有新回复'), JSON.stringify(pnn.data.list.map((n) => n.title)));

    const pr = await api('POST', `/api/messages/threads/${th.data}/replies`, { as: PARENT, body: { content: '谢谢老师！' } });
    const tl2 = await api('GET', '/api/messages/threads', { as: HT, query: { keyword: title } });
    const d2 = await api('GET', `/api/messages/threads/${th.data}`, { as: PARENT });
    check('H08 家长再次回复后主题回到“待回复”，教师未读 1；往来记录共 3 条且顺序正确', pr.code === 200 && tl2.data.list[0].status === 'OPEN' && tl2.data.list[0].unread === 1 && d2.data.replies.map((r) => r.content).join('|') === '王老师您好，想了解一下孩子最近在学校的表现。|您好！孩子最近表现很好，课堂上很积极。|谢谢老师！', JSON.stringify(d2.data?.replies?.map((r) => r.content)));
    check('H09 回复带“是否本人发送”标记', d2.data.replies[0].mine === true && d2.data.replies[1].mine === false, JSON.stringify(d2.data.replies.map((r) => r.mine)));

    const cl = await api('PUT', `/api/messages/threads/${th.data}/close`, { as: HT });
    const c1 = await api('GET', `/api/messages/threads`, { as: HT, query: { keyword: title } });
    await api('POST', `/api/messages/threads/${th.data}/replies`, { as: PARENT, body: { content: '还想再请教一个问题。' } });
    const c2 = await api('GET', `/api/messages/threads`, { as: HT, query: { keyword: title } });
    check('H10 教师可关闭主题；家长继续回复会重新打开', cl.code === 200 && c1.data.list[0].status === 'CLOSED' && c2.data.list[0].status === 'OPEN', `${c1.data.list[0]?.status}/${c2.data.list[0]?.status}`);

    const outsider = await api('GET', `/api/messages/threads/${th.data}`, { as: OTHER_PARENT });
    const closeP = await api('PUT', `/api/messages/threads/${th.data}/close`, { as: PARENT });
    check('H11 非参与人不能查看留言；家长不能关闭主题', outsider.code === 403 && closeP.code === 403, `${outsider.code}/${closeP.code}`);

    const t2 = await api('POST', '/api/messages/threads', { as: MATH, body: { title: `验收-教师发起-${stamp()}`, category: 'SUGGEST', studentId: 101, content: '家长您好，建议加强数学练习。' } });
    const t2d = await api('GET', `/api/messages/threads/${t2.data}`, { as: PARENT });
    check('H12 任课教师发起留言，自动对接该学生的家长', t2.code === 200 && t2d.code === 200 && t2d.data.thread.teacherName === '李强', JSON.stringify(t2d.data?.thread));
    const t3 = await api('POST', '/api/messages/threads', { as: 't010', body: { title: 'x', category: 'CONSULT', studentId: 101, content: 'x' } });
    const t4 = await api('POST', '/api/messages/threads', { as: MATH, body: { title: 'x', category: 'CONSULT', content: '未选学生' } });
    check('H13 教师不能向非任教班级学生发起留言；教师发起必须选择学生', t3.code === 403 && t4.code === 400, `${t3.code}/${t4.code}`);

    const t5 = await api('POST', '/api/messages/threads', { as: PARENT, body: { title: '指定数学老师', category: 'CONSULT', teacherId: 3, content: '李老师好' } });
    const t5d = await api('GET', `/api/messages/threads/${t5.data}`, { as: MATH });
    const t6 = await api('POST', '/api/messages/threads', { as: PARENT, body: { title: 'x', category: 'CONSULT', teacherId: 12, content: 'x' } });
    check('H14 家长可指定任课教师；不能指定非本班教师', t5.code === 200 && t5d.data.thread.teacherName === '李强' && t6.code === 400, JSON.stringify([t5.code, t6.code]));
  }

  // =====================================================================
  section('I. 系统管理');
  // =====================================================================
  {
    const ct = await api('POST', '/api/admin/users', { as: 'admin', body: { username: 't900', realName: '验收教师', role: 'TEACHER', gender: 1 } });
    const tl = await api('POST', '/api/auth/login', { as: null, body: { username: 't900', password: '123456' } });
    check('I01 新增教师账号，默认密码 123456 可登录', ct.code === 200 && tl.code === 200, JSON.stringify(ct));

    const dup = await api('POST', '/api/admin/users', { as: 'admin', body: { username: 't900', realName: '重复', role: 'TEACHER' } });
    const badName = await api('POST', '/api/admin/users', { as: 'admin', body: { username: '1ab', realName: '非法账号', role: 'TEACHER' } });
    check('I02 账号重复、账号格式不合法均被拒绝', dup.code !== 200 && badName.code === 400, `${dup.code}/${badName.code}`);

    const cs = await api('POST', '/api/admin/users', { as: 'admin', body: { username: 's900', realName: '验收学生', role: 'STUDENT', gender: 2, studentNo: '20260199', classId: 1 } });
    const cp = await api('POST', '/api/admin/users', { as: 'admin', body: { username: 'p900', realName: '验收家长', role: 'PARENT', studentId: cs.data } });
    const pl = await api('POST', '/api/auth/login', { as: null, body: { username: 'p900', password: '123456' } });
    check('I03 新增学生并绑定家长账号，家长可登录', cs.code === 200 && cp.code === 200 && pl.code === 200 && pl.data.user.studentName === '验收学生' && pl.data.user.className === '高一(1)班', JSON.stringify(pl.data?.user));
    const dupNo = await api('POST', '/api/admin/users', { as: 'admin', body: { username: 's901', realName: '重复学号', role: 'STUDENT', studentNo: '20260199', classId: 1 } });
    const dupBind = await api('POST', '/api/admin/users', { as: 'admin', body: { username: 'p901', realName: '重复绑定', role: 'PARENT', studentId: cs.data } });
    const noClass = await api('POST', '/api/admin/users', { as: 'admin', body: { username: 's902', realName: '无班级', role: 'STUDENT', studentNo: '20260198' } });
    check('I04 学号重复、重复绑定家长、学生未选班级均被拒绝', dupNo.code !== 200 && dupBind.code !== 200 && noClass.code === 400, `${dupNo.code}/${dupBind.code}/${noClass.code}`);

    const up = await api('PUT', `/api/admin/users/${cs.data}`, { as: 'admin', body: { username: 's900', realName: '验收学生（改）', role: 'STUDENT', gender: 2, studentNo: '20260199', classId: 1 } });
    const page = await api('GET', '/api/admin/users', { as: 'admin', query: { keyword: '验收学生（改）', role: 'STUDENT' } });
    check('I05 修改账号资料后可按姓名检索到', up.code === 200 && page.data.total === 1 && page.data.list[0].realName === '验收学生（改）', JSON.stringify(page.data?.list));
    const byChild = await api('GET', '/api/admin/users', { as: 'admin', query: { keyword: '验收学生（改）', role: 'PARENT' } });
    check('I06 按孩子姓名可检索到家长账号', byChild.data.total === 1 && byChild.data.list[0].username === 'p900', JSON.stringify(byChild.data?.list));
    const chRole = await api('PUT', `/api/admin/users/${cs.data}`, { as: 'admin', body: { username: 's900', realName: 'x', role: 'TEACHER' } });
    check('I07 账号角色创建后不可修改', chRole.code === 400, JSON.stringify(chRole));

    await api('PUT', '/api/auth/password', { as: 'p900', body: { oldPassword: '123456', newPassword: 'abc12345' } });
    const rst = await api('PUT', `/api/admin/users/${cp.data}/reset-password`, { as: 'admin' });
    const relog = await api('POST', '/api/auth/login', { as: null, body: { username: 'p900', password: '123456' } });
    check('I08 重置密码后可用默认密码登录', rst.code === 200 && relog.code === 200, `${rst.code}/${relog.code}`);

    const dis = await api('PUT', `/api/admin/users/${cp.data}/status`, { as: 'admin', query: { status: 0 } });
    const disLogin = await api('POST', '/api/auth/login', { as: null, body: { username: 'p900', password: '123456' } });
    const en = await api('PUT', `/api/admin/users/${cp.data}/status`, { as: 'admin', query: { status: 1 } });
    check('I09 停用账号后无法登录，启用后恢复', dis.code === 200 && disLogin.code !== 200 && /停用/.test(disLogin.message) && en.code === 200, JSON.stringify(disLogin));

    const delHead = await api('DELETE', '/api/admin/users/2', { as: 'admin' });
    const delHasParent = await api('DELETE', `/api/admin/users/${cs.data}`, { as: 'admin' });
    const delParent = await api('DELETE', `/api/admin/users/${cp.data}`, { as: 'admin' });
    const delStudent = await api('DELETE', `/api/admin/users/${cs.data}`, { as: 'admin' });
    const delTeacher = await api('DELETE', `/api/admin/users/${ct.data}`, { as: 'admin' });
    const delSelf = await api('DELETE', '/api/admin/users/1', { as: 'admin' });
    check('I10 班主任教师、已绑定家长的学生不能删除', delHead.code !== 200 && /班主任/.test(delHead.message) && delHasParent.code !== 200, JSON.stringify([delHead.message, delHasParent.message]));
    check('I11 无业务数据的家长、学生、教师可以删除；不能删除自己', delParent.code === 200 && delStudent.code === 200 && delTeacher.code === 200 && delSelf.code !== 200, `${delParent.code}/${delStudent.code}/${delTeacher.code}/${delSelf.code}`);

    // 班级
    const cc = await api('POST', '/api/admin/classes', { as: 'admin', body: { className: '高一(9)班', gradeName: '高一', classNo: 9, enrollmentYear: 2026, headTeacherId: 2 } });
    const dupC = await api('POST', '/api/admin/classes', { as: 'admin', body: { className: '高一(9)班', gradeName: '高一', classNo: 9, enrollmentYear: 2026 } });
    const badHT = await api('POST', '/api/admin/classes', { as: 'admin', body: { className: '高一(10)班', gradeName: '高一', classNo: 10, enrollmentYear: 2026, headTeacherId: 101 } });
    const uc = await api('PUT', `/api/admin/classes/${cc.data}`, { as: 'admin', body: { className: '高一(9)班', gradeName: '高一', classNo: 9, enrollmentYear: 2026, classroom: '明德楼301' } });
    const dc = await api('DELETE', `/api/admin/classes/${cc.data}`, { as: 'admin' });
    const delUsed = await api('DELETE', '/api/admin/classes/1', { as: 'admin' });
    check('I12 班级：新增成功；名称重复、班主任非教师被拒绝', cc.code === 200 && dupC.code !== 200 && badHT.code === 400, `${cc.code}/${dupC.code}/${badHT.code}`);
    check('I13 班级：可修改；空班级可删除，有学生的班级不能删除', uc.code === 200 && dc.code === 200 && delUsed.code !== 200, `${uc.code}/${dc.code}/${delUsed.code}`);
    const cl = await api('GET', '/api/admin/classes', { as: 'admin' });
    check('I14 班级列表含班主任姓名与学生人数（高一(1)班 20 人）', cl.data.list.length === 4 && cl.data.list.find((x) => x.id === 1).studentCount === 20 && cl.data.list.find((x) => x.id === 1).headTeacherName === '王丽', JSON.stringify(cl.data.list.map((x) => [x.className, x.headTeacherName, x.studentCount])));

    // 科目
    const csj = await api('POST', '/api/admin/subjects', { as: 'admin', body: { subjectName: '通用技术', fullScore: 100, sortOrder: 10 } });
    const dsj = await api('DELETE', `/api/admin/subjects/${csj.data}`, { as: 'admin' });
    const dused = await api('DELETE', '/api/admin/subjects/1', { as: 'admin' });
    check('I15 科目：可新增删除；已有成绩数据的科目不能删除（可停用）', csj.code === 200 && dsj.code === 200 && dused.code !== 200 && /停用/.test(dused.message), `${csj.code}/${dsj.code}/${dused.code}`);

    // 学期
    const ct2 = await api('POST', '/api/admin/terms', { as: 'admin', body: { termName: '2098-2099学年第一学期', schoolYear: '2098-2099', termType: 1, startDate: '2098-09-01', endDate: '2099-01-20' } });
    const badTerm = await api('POST', '/api/admin/terms', { as: 'admin', body: { termName: '错误学期', schoolYear: 'x', termType: 1, startDate: '2099-02-01', endDate: '2099-01-01' } });
    await api('PUT', `/api/admin/terms/${ct2.data}/current`, { as: 'admin' });
    const cur = await api('GET', '/api/common/current-term', { as: 'admin' });
    const delCur = await api('DELETE', `/api/admin/terms/${ct2.data}`, { as: 'admin' });
    await api('PUT', '/api/admin/terms/2/current', { as: 'admin' });
    const delTerm = await api('DELETE', `/api/admin/terms/${ct2.data}`, { as: 'admin' });
    const cur2 = await api('GET', '/api/common/current-term', { as: 'admin' });
    check('I16 学期：新增、设为当前学期、当前学期不可删除、恢复后可删除', ct2.code === 200 && cur.data.id === ct2.data && delCur.code !== 200 && delTerm.code === 200 && cur2.data.id === 2 && badTerm.code === 400, `${ct2.code}/${cur.data?.id}/${delCur.code}/${delTerm.code}/${cur2.data?.id}`);

    // 任课安排
    const before = await api('GET', '/api/admin/teachings', { as: 'admin', query: { classId: 1 } });
    const saveT = await api('POST', '/api/admin/teachings', { as: 'admin', body: { classId: 1, items: [{ teacherId: 3, subjectId: 2 }, { teacherId: 2, subjectId: 1 }] } });
    const afterT = await api('GET', '/api/admin/teachings', { as: 'admin', query: { classId: 1 } });
    const dupT = await api('POST', '/api/admin/teachings', { as: 'admin', body: { classId: 1, items: [{ teacherId: 3, subjectId: 2 }, { teacherId: 4, subjectId: 2 }] } });
    const restore = await api('POST', '/api/admin/teachings', { as: 'admin', body: { classId: 1, items: before.data.map((t) => ({ teacherId: t.teacherId, subjectId: t.subjectId })) } });
    const restored = await api('GET', '/api/admin/teachings', { as: 'admin', query: { classId: 1 } });
    check('I17 任课安排：整体保存替换、同班同科不能有两位教师、可还原', saveT.code === 200 && afterT.data.length === 2 && dupT.code === 400 && restore.code === 200 && restored.data.length === before.data.length, `${afterT.data?.length}/${dupT.code}/${restored.data?.length}`);
    const myT = await api('GET', '/api/common/my-teachings', { as: HT });
    check('I18 教师查看自己的任课安排（t001：高一(1)班、高一(2)班语文）', myT.code === 200 && myT.data.length === 2 && myT.data.some((t) => t.headTeacher), JSON.stringify(myT.data));

    // 学生批量导入
    const tpl = await api('GET', '/api/admin/users/import-template', { as: 'admin', raw: true });
    check('I19 下载学生导入模板为有效 xlsx', tpl.status === 200 && isXlsx(tpl.buffer), `${tpl.status}`);
    const form = new FormData();
    form.append('file', new Blob([tpl.buffer], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' }), 'students.xlsx');
    const imp = await api('POST', '/api/admin/users/import', { as: 'admin', query: { classId: 1 }, form });
    const impLogin = await api('POST', '/api/auth/login', { as: null, body: { username: 'p20260401', password: '123456' } });
    check('I20 导入学生 1 名，并自动创建家长账号（p+学号，默认密码）', imp.code === 200 && imp.data.success === 1 && imp.data.fail === 0 && impLogin.code === 200 && impLogin.data.user.studentName === '张三', JSON.stringify(imp.data));
    const imp2 = await api('POST', '/api/admin/users/import', { as: 'admin', query: { classId: 1 }, form: (() => { const f = new FormData(); f.append('file', new Blob([tpl.buffer]), 's.xlsx'); return f; })() });
    check('I21 重复导入同一学号被拒绝并给出错误行号', imp2.code === 200 && imp2.data.success === 0 && imp2.data.fail === 1 && /第2行/.test(imp2.data.errors[0]), JSON.stringify(imp2.data));
    const newStudent = await api('GET', '/api/admin/users', { as: 'admin', query: { keyword: '20260401', role: 'STUDENT' } });
    const newParent = await api('GET', '/api/admin/users', { as: 'admin', query: { keyword: '20260401', role: 'PARENT' } });
    await api('DELETE', `/api/admin/users/${newParent.data.list[0].id}`, { as: 'admin' });
    await api('DELETE', `/api/admin/users/${newStudent.data.list[0].id}`, { as: 'admin' });

    const xlsx = await api('GET', '/api/admin/users/export', { as: 'admin', raw: true, query: { role: 'TEACHER' } });
    check('I22 导出账号列表 Excel', xlsx.status === 200 && isXlsx(xlsx.buffer), `${xlsx.status}`);

    const logs = await api('GET', '/api/admin/logs', { as: 'admin', query: { module: '登录管理', size: 20 } });
    const logs2 = await api('GET', '/api/admin/logs', { as: 'admin', query: { keyword: 'admin', size: 200 } });
    check('I23 操作日志记录了登录、业务操作及结果', logs.code === 200 && logs.data.total > 0 && logs2.data.list.some((l) => l.module === '账号管理' && l.operation === '新增账号') && logs2.data.list.some((l) => l.module === '请假管理' && l.result === 'SUCCESS'), JSON.stringify(logs2.data.list.slice(0, 5).map((l) => [l.module, l.operation, l.result])));
    const logFail = await api('GET', '/api/admin/logs', { as: 'admin', query: { module: '登录管理', size: 200 } });
    check('I24 失败的操作（密码错误）也被记录为 FAIL', logFail.data.list.some((l) => l.result === 'FAIL' && l.module === '登录管理' && /账号或密码错误/.test(l.errorMsg)), JSON.stringify(logFail.data.list.filter((l) => l.result === 'FAIL').slice(0, 2)));
  }

  // =====================================================================
  section('J. 首页看板 / 公共数据 / 通知中心 / 文件');
  // =====================================================================
  {
    for (const [name, role] of [['admin', '管理员'], ['t001', '教师'], ['p20260101', '家长'], ['s20260101', '学生']]) {
      const d = await api('GET', '/api/dashboard', { as: name });
      check(`J01 ${role}首页看板返回统计卡片、图表与待办`, d.code === 200 && !!d.data.cards && !!d.data.charts && Array.isArray(d.data.todos) && d.data.badge && !!d.data.currentTerm, JSON.stringify(d.data).slice(0, 200));
    }
    const da = await api('GET', '/api/dashboard', { as: 'admin' });
    check('J02 管理员看板：师生数量与图表数据正确', da.data.cards.teachers >= 11 && da.data.cards.students >= 72 && da.data.charts.classStudents.names.length === 4 && da.data.charts.classStudents.values.reduce((a, b) => a + b, 0) === da.data.cards.students, JSON.stringify(da.data.cards));
    const dt = await api('GET', '/api/dashboard', { as: HT });
    check('J03 教师看板：待审批请假、待批改作业、任课班级数', dt.data.cards.classCount === 2 && dt.data.cards.headClassCount === 1 && typeof dt.data.cards.pendingLeaves === 'number' && typeof dt.data.cards.pendingReviews === 'number', JSON.stringify(dt.data.cards));
    const dp = await api('GET', '/api/dashboard', { as: PARENT });
    check('J04 家长看板：最近一次成绩、成绩趋势、成长档案分布', dp.data.latestExam && dp.data.charts.trend.names.length === 3 && dp.data.charts.growth.length > 0 && dp.data.cards.studentName === '余明轩', JSON.stringify(dp.data.cards));
    const ds = await api('GET', '/api/dashboard', { as: STUDENT });
    check('J05 学生看板：作业待办与未读通知', typeof ds.data.cards.homeworkTodo === 'number' && typeof ds.data.cards.unreadNotices === 'number', JSON.stringify(ds.data.cards));

    const sub = await api('GET', '/api/common/subjects', { as: STUDENT });
    const terms = await api('GET', '/api/common/terms', { as: STUDENT });
    const stu = await api('GET', '/api/common/students?classId=1', { as: HT });
    const fam = await api('GET', '/api/common/student-family?studentId=101', { as: HT });
    check('J06 公共数据：9 个科目、2 个学期、班级名单 20 人、学生家长信息', sub.data.length === 9 && terms.data.length === 2 && stu.data.length === 20 && fam.data.parent.username === 'p20260101', JSON.stringify(fam.data?.parent));

    const n0 = await api('GET', '/api/notifications/unread-count', { as: STUDENT });
    const list = await api('GET', '/api/notifications', { as: STUDENT, query: { size: 5 } });
    await api('PUT', '/api/notifications/read-all', { as: STUDENT });
    const n1 = await api('GET', '/api/notifications/unread-count', { as: STUDENT });
    check('J07 通知中心：未读数 > 0，全部已读后归零', n0.data.count > 0 && list.data.list.length > 0 && n1.data.count === 0, JSON.stringify([n0.data, n1.data]));
    const other = await api('GET', '/api/notifications/unread-count', { as: PARENT });
    check('J08 全部已读仅影响本人', other.data.count > 0, JSON.stringify(other.data));

    const up = await uploadText(HT, '证明材料.txt');
    const got = await fetch(BASE + up.url);
    const text = got.ok ? await got.text() : '';
    check('J09 上传附件后可通过返回的 URL 访问，内容一致', got.status === 200 && text === '家校互通平台附件测试内容', `${got.status}`);
    const exe = new FormData();
    exe.append('file', new Blob([Buffer.from('MZ')]), 'virus.exe');
    const bad = await api('POST', '/api/files/upload', { as: HT, form: exe });
    check('J10 不允许上传的文件类型（.exe）被拒绝', bad.code === 400 && /不支持的文件类型/.test(bad.message), JSON.stringify(bad));

    const docs = await fetch(BASE + '/v3/api-docs');
    const openapi = docs.ok ? await docs.json() : {};
    const paths = Object.keys(openapi.paths || {});
    const operations = Object.values(openapi.paths || {}).reduce((n, p) => n + Object.keys(p).length, 0);
    check('J11 Swagger 接口文档可用，接口操作数 > 100', docs.status === 200 && operations > 100, `paths=${paths.length} operations=${operations}`);
    const ui = await fetch(BASE + '/swagger-ui/index.html');
    check('J12 Swagger UI 页面可访问', ui.status === 200, String(ui.status));
  }

  // =====================================================================
  section('K. 安全加固');
  // =====================================================================
  {
    // 响应头
    const head = await fetch(BASE + '/api/auth/me', { headers: { Authorization: 'Bearer ' + (await tokenOf('admin')) } });
    check('K01 接口响应包含 X-Content-Type-Options: nosniff 与 X-Frame-Options: DENY', head.headers.get('x-content-type-options') === 'nosniff' && head.headers.get('x-frame-options') === 'DENY', `${head.headers.get('x-content-type-options')} / ${head.headers.get('x-frame-options')}`);
    check('K02 接口响应禁止缓存（Cache-Control: no-store）', /no-store/.test(head.headers.get('cache-control') || ''), String(head.headers.get('cache-control')));

    // 上传的文本类文件进入浏览器沙箱
    const txt = new FormData();
    txt.append('file', new Blob(['<script>alert(1)</script>纯文本内容'], { type: 'text/plain' }), '说明.txt');
    const up = await api('POST', '/api/files/upload', { as: HT, form: txt });
    const fileRes = await fetch(BASE + up.data.url);
    check('K03 上传的非图片类文件响应带 Content-Security-Policy: sandbox（即使含脚本也无法执行）', fileRes.status === 200 && /sandbox/.test(fileRes.headers.get('content-security-policy') || '') && /nosniff/.test(fileRes.headers.get('x-content-type-options') || ''), `${up.data.url} / ${fileRes.headers.get('content-security-policy')}`);

    // JWT 被篡改
    const raw = await tokenOf('admin');
    const tam = await fetch(BASE + '/api/auth/me', { headers: { Authorization: 'Bearer ' + raw.slice(0, -6) + 'AAAAAA' } }).then((r) => r.json());
    check('K04 被篡改的 JWT 被拒绝（401）', tam.code === 401, JSON.stringify(tam));

    // 超长内容
    const long = await api('POST', '/api/notices', { as: HT, body: { title: '超长正文测试', content: '长'.repeat(20001), noticeType: 'CLASS', scopeType: 'CLASS', targetClassId: 1 } });
    const longMsg = await api('POST', `/api/messages/threads`, { as: PARENT, body: { title: '超长留言测试', category: 'CONSULT', content: '长'.repeat(2001) } });
    check('K05 超长正文 / 留言被长度校验拒绝（400）', long.code === 400 && /不能超过/.test(long.message) && longMsg.code === 400, `${long.code} ${long.message} / ${longMsg.code}`);

    // 登录失败锁定
    const cu = await api('POST', '/api/admin/users', { as: 'admin', body: { username: 't905', realName: '锁定测试', role: 'TEACHER' } });
    const fails = [];
    for (let i = 0; i < 5; i++) {
      fails.push(await api('POST', '/api/auth/login', { as: null, body: { username: 't905', password: 'wrong' } }));
    }
    const locked = await api('POST', '/api/auth/login', { as: null, body: { username: 't905', password: '123456' } });
    check('K06 连续 5 次密码错误后账号被临时锁定，密码正确也拒绝登录', fails.every((f) => f.code !== 200) && locked.code !== 200 && /锁定/.test(locked.message), JSON.stringify(locked));
    const lockLogs = await api('GET', '/api/admin/logs', { as: 'admin', query: { module: '登录管理', size: 10 } });
    check('K07 登录失败与锁定均写入操作日志', lockLogs.data.list.some((l) => l.result === 'FAIL' && /锁定/.test(l.errorMsg)), JSON.stringify(lockLogs.data.list.slice(0, 3).map((l) => [l.username, l.result, l.errorMsg])));
    await api('DELETE', `/api/admin/users/${cu.data}`, { as: 'admin' });

    // 管理员重置密码 / 停用账号后，旧令牌立即失效
    const oldT = await tokenOf('s20260102');
    await api('PUT', '/api/admin/users/102/reset-password', { as: 'admin' });
    const meAfter = await fetch(BASE + '/api/auth/me', { headers: { Authorization: 'Bearer ' + oldT } }).then((r) => r.json());
    check('K08 管理员重置密码后，该用户已登录的令牌立即失效（401）', meAfter.code === 401, JSON.stringify(meAfter));
    tokens['s20260102'] = (await api('POST', '/api/auth/login', { as: null, body: { username: 's20260102', password: '123456' } })).data.token;
    const t102 = tokens['s20260102'];
    await api('PUT', '/api/admin/users/102/status', { as: 'admin', query: { status: 0 } });
    const meDisabled = await fetch(BASE + '/api/auth/me', { headers: { Authorization: 'Bearer ' + t102 } }).then((r) => r.json());
    await api('PUT', '/api/admin/users/102/status', { as: 'admin', query: { status: 1 } });
    check('K09 账号被停用后其令牌立即失效（401）', meDisabled.code === 401 && /停用/.test(meDisabled.message), JSON.stringify(meDisabled));
    delete tokens['s20260102'];
  }
}

async function uploadText(as, filename) {
  const form = new FormData();
  form.append('file', new Blob(['家校互通平台附件测试内容'], { type: 'text/plain' }), filename);
  const res = await api('POST', '/api/files/upload', { as, form });
  if (res.code !== 200) {
    throw new Error('上传失败：' + JSON.stringify(res));
  }
  return res.data;
}

main()
  .catch((err) => {
    console.error('\n验收脚本执行中断：', err);
    results.push({ name: '脚本执行中断', pass: false, detail: String(err.stack || err) });
  })
  .finally(() => {
    const passed = results.filter((r) => r.pass).length;
    const failed = results.length - passed;
    const duration = Math.round((Date.now() - startedAt.getTime()) / 1000);
    console.log(`\n========== 验收结果 ==========`);
    console.log(`用例总数：${results.length}   通过：${passed}   失败：${failed}   耗时：${duration}s`);
    if (failed > 0) {
      console.log('失败用例：');
      results.filter((r) => !r.pass).forEach((r) => console.log(`  ✗ ${r.name}\n      ${r.detail}`));
    }
    mkdirSync(dirname(OUT), { recursive: true });
    writeFileSync(OUT, JSON.stringify({
      base: BASE, startedAt: startedAt.toISOString(), durationSeconds: duration,
      total: results.length, passed, failed, results,
    }, null, 2), 'utf8');
    console.log(`结果已写入：${OUT}`);
    process.exitCode = failed > 0 ? 1 : 0;
  });
