# -*- coding: utf-8 -*-
"""
演示数据生成脚本
================================================
用途：为“基于Web的高中家校协同智慧互通平台”生成一套完整的演示数据，
      输出 sql/02_demo_data.sql，可直接导入 MySQL。

用法（在项目根目录执行）：
    python scripts/gen_demo_data.py

说明：
  1. 随机数使用固定种子，多次生成的结果完全一致；
  2. 所有演示账号的密码均为 123456（BCcrypt 加密存储）；
  3. 若本机未安装 bcrypt 库，会退回到内置的密码哈希，不影响使用。
"""
import os
import random
import sys
from datetime import date, datetime, timedelta

SEED = 20261128
NOW = datetime(2026, 11, 28, 12, 0, 0)   # 演示数据的“当前时间”
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'sql', '02_demo_data.sql')

rng = random.Random(SEED)


# =====================================================================
# 工具函数
# =====================================================================
def q(v):
    """把 Python 值转成 SQL 字面量"""
    if v is None:
        return 'NULL'
    if isinstance(v, bool):
        return '1' if v else '0'
    if isinstance(v, datetime):
        return "'" + v.strftime('%Y-%m-%d %H:%M:%S') + "'"
    if isinstance(v, date):
        return "'" + v.isoformat() + "'"
    if isinstance(v, (int, float)):
        return str(v)
    return "'" + str(v).replace('\\', '\\\\').replace("'", "''") + "'"


def insert(table, cols, rows):
    """生成多行 INSERT 语句"""
    if not rows:
        return ''
    lines = [f"({', '.join(q(r.get(c)) for c in cols)})" for r in rows]
    return f"-- {table}：{len(rows)} 行\nINSERT INTO {table} ({', '.join(cols)}) VALUES\n" + ",\n".join(lines) + ";\n"


def gauss(mean, sd, lo=None, hi=None):
    v = rng.gauss(mean, sd)
    v = max(lo, v) if lo is not None else v
    return min(hi, v) if hi is not None else v


def rand_dt(start, end):
    return start + timedelta(seconds=rng.randint(0, max(0, int((end - start).total_seconds()))))


def ranks(pairs):
    """竞赛排名：并列同名次，如 1,2,2,4。pairs: [(key, value)]"""
    ordered = sorted(pairs, key=lambda x: -x[1])
    result, last_value, last_rank = {}, None, 0
    for i, (k, v) in enumerate(ordered, start=1):
        if v != last_value:
            last_rank, last_value = i, v
        result[k] = last_rank
    return result


def pick(seq):
    return rng.choice(seq)


def phone():
    return '13' + ''.join(str(rng.randint(0, 9)) for _ in range(9))


def password_hash():
    try:
        import bcrypt  # noqa
        h = bcrypt.hashpw(b'123456', bcrypt.gensalt(10)).decode()
        return h.replace('$2b$', '$2a$', 1)
    except Exception:
        # 内置哈希（123456），未安装 bcrypt 库时使用
        return '$2a$10$z6Vc/Iwfmt3k5xPfubPXRecRLV/szbyhMyWB/GoIg1CBtQ5UDA.7m'


# =====================================================================
# 1. 基础数据：角色、班级、科目、学期、教师
# =====================================================================
ADMIN_ID = 1
admin = dict(id=ADMIN_ID, username='admin', password=password_hash(), real_name='刘志强', role='ADMIN',
             gender=1, phone='13800000001', remark='学校教务处管理员')

subjects = [
    ('语文', 150), ('数学', 150), ('英语', 150), ('物理', 100), ('化学', 100),
    ('生物', 100), ('思想政治', 100), ('历史', 100), ('地理', 100),
]
subject_rows, full_score, subject_name = [], {}, {}
for i, (name, fs) in enumerate(subjects, start=1):
    subject_rows.append(dict(id=i, subject_name=name, full_score=fs, sort_order=i, status=1))
    full_score[i], subject_name[i] = fs, name

terms = [
    dict(id=1, term_name='2025-2026学年第二学期', school_year='2025-2026', term_type=2,
         start_date=date(2026, 2, 23), end_date=date(2026, 7, 5), is_current=0),
    dict(id=2, term_name='2026-2027学年第一学期', school_year='2026-2027', term_type=1,
         start_date=date(2026, 9, 1), end_date=date(2027, 1, 29), is_current=1),
]
CUR_TERM = 2

# (用户ID, 账号, 姓名, 性别, 任教学科, 任教班级, 是否班主任)
TEACHER_DEF = [
    (2,  't001', '王丽', 2, 1, [1, 2], 1),
    (3,  't002', '李强', 1, 2, [1, 2, 3], 2),
    (4,  't003', '陈静', 2, 3, [1, 2, 3, 4], 3),
    (5,  't004', '赵鹏', 1, 4, [1, 2, 3, 4], None),
    (6,  't005', '孙悦', 2, 5, [1, 2, 3], None),
    (7,  't006', '周涛', 1, 6, [1, 2, 3], None),
    (8,  't007', '吴敏', 2, 7, [1, 2, 3, 4], None),
    (9,  't008', '郑凯', 1, 8, [1, 2, 3], None),
    (10, 't009', '冯雪', 2, 9, [1, 2, 3], None),
    (11, 't010', '何军', 1, 1, [4], 4),
    (12, 't011', '刘芳', 2, 2, [4], None),
]

teachers, teaching, head_teacher_of = [], [], {}
for tid, uname, name, gender, sid, classes, head_of in TEACHER_DEF:
    teachers.append(dict(id=tid, username=uname, password=password_hash(), real_name=name, role='TEACHER',
                         gender=gender, phone=phone(), status=1))
    for cid in classes:
        teaching.append(dict(teacher_id=tid, subject_id=sid, class_id=cid))
    if head_of:
        head_teacher_of[head_of] = tid

# 班级：(班级ID, 年级, 班号, 入学年份, 学籍号前缀, 学生人数)
CLASS_DEF = [
    (1, '高一', 1, 2026, '202601', 20),
    (2, '高一', 2, 2026, '202602', 20),
    (3, '高一', 3, 2026, '202603', 20),
    (4, '高二', 1, 2025, '202501', 12),
]
clazz_rows, grade_of, students_of = [], {}, {}
for cid, grade, no, year, prefix, cnt in CLASS_DEF:
    clazz_rows.append(dict(id=cid, class_name=f'{grade}({no})班', grade_name=grade, class_no=no,
                           enrollment_year=year, head_teacher_id=head_teacher_of.get(cid),
                           classroom=f'明德楼{year % 100}0{no}', status=1))
    grade_of[cid] = grade

# =====================================================================
# 2. 学生与家长
# =====================================================================
SURNAMES = list('张王李赵刘陈杨黄周吴徐孙马朱胡郭何高林罗郑梁谢宋唐许韩冯邓曹彭曾肖田董袁潘蒋蔡余杜叶程苏魏吕丁任沈')
GIVEN_M = ['浩宇', '子轩', '俊杰', '明轩', '宇航', '泽楷', '博文', '家豪', '思远', '皓轩', '梓豪', '一鸣', '天佑',
           '睿哲', '嘉诚', '昊然', '志强', '文博', '立轩', '晨阳', '子墨', '毅恒', '锦程', '凯文', '振宇', '沛然',
           '冠霖', '景行', '绍辉', '英杰', '鸿飞', '瑞泽']
GIVEN_F = ['雨桐', '欣怡', '诗涵', '梓萱', '可馨', '梦琪', '静怡', '若曦', '语嫣', '雅婷', '思琪', '佳怡', '晓彤',
           '雪儿', '婉清', '心怡', '诗琪', '钰彤', '芷若', '书瑶', '欣妍', '依诺', '沐晴', '清越', '慧敏', '嘉怡',
           '舒涵', '悦然', '知微', '安宁', '芊羽', '乐瑶']
GIVEN_PARENT_M = ['建国', '志明', '伟', '强', '军', '磊', '勇', '涛', '斌', '波', '辉', '鹏', '华', '锋', '海涛', '文辉']

used_names = set()


def gen_name(gender):
    while True:
        name = pick(SURNAMES) + pick(GIVEN_M if gender == 1 else GIVEN_F)
        if name not in used_names:
            used_names.add(name)
            return name


students, parents = [], []
STUDENT_BASE = 101
PARENT_OFFSET = 1000
seq = 0
for cid, grade, no, year, prefix, cnt in CLASS_DEF:
    students_of[cid] = []
    for k in range(1, cnt + 1):
        sid = STUDENT_BASE + seq
        seq += 1
        gender = 1 if rng.random() < 0.5 else 2
        name = gen_name(gender)
        stu = dict(id=sid, username=f's{prefix}{k:02d}', password=password_hash(), real_name=name, role='STUDENT',
                   gender=gender, phone='', student_no=f'{prefix}{k:02d}', class_id=cid,
                   ability=gauss(0.66, 0.15, 0.22, 0.97),
                   factor={s: gauss(0, 0.10) for s in full_score})
        students.append(stu)
        students_of[cid].append(stu)
        pname = name[0] + pick(GIVEN_PARENT_M)
        parents.append(dict(id=sid + PARENT_OFFSET, username=f'p{prefix}{k:02d}', password=password_hash(),
                            real_name=pname, role='PARENT', gender=1, phone=phone(), student_id=sid))
parent_of = {p['student_id']: p for p in parents}

# =====================================================================
# 3. 考试与成绩
# =====================================================================
exams = [
    dict(id=1, exam_name='十月月考', term_id=CUR_TERM, grade_name='高一', exam_type='MONTHLY',
         exam_date=date(2026, 10, 15), status='PUBLISHED', description='本学期第一次月考，考查开学至10月中旬教学内容。', created_by=ADMIN_ID),
    dict(id=2, exam_name='期中考试', term_id=CUR_TERM, grade_name='高一', exam_type='MIDTERM',
         exam_date=date(2026, 11, 12), status='PUBLISHED', description='全年级统一期中考试，考试结果已向家长发布。', created_by=ADMIN_ID),
    dict(id=3, exam_name='十二月月考', term_id=CUR_TERM, grade_name='高一', exam_type='MONTHLY',
         exam_date=date(2026, 12, 9), status='ENTRY', description='成绩录入中，发布后家长与学生方可查看。', created_by=ADMIN_ID),
    dict(id=4, exam_name='十月月考', term_id=CUR_TERM, grade_name='高二', exam_type='MONTHLY',
         exam_date=date(2026, 10, 16), status='PUBLISHED', description='高二年级十月月考。', created_by=ADMIN_ID),
    dict(id=5, exam_name='期中考试', term_id=CUR_TERM, grade_name='高二', exam_type='MIDTERM',
         exam_date=date(2026, 11, 11), status='PUBLISHED', description='高二年级期中考试。', created_by=ADMIN_ID),
]

scores, score_totals, exam_rank_cache = [], [], {}
for exam in exams:
    if exam['status'] != 'PUBLISHED':
        continue
    eid, created = exam['id'], datetime.combine(exam['exam_date'] + timedelta(days=3), datetime.min.time()) + timedelta(hours=18)
    shift = -0.03 if exam['exam_type'] == 'MIDTERM' else 0.0
    by_subject = {}      # subject_id -> {student_id: score}
    for cid, grade, no, year, prefix, cnt in CLASS_DEF:
        if grade != exam['grade_name']:
            continue
        for stu in students_of[cid]:
            for s in full_score:
                # 固定制造一例缺考，便于演示“未录入/缺考”的处理
                if exam['id'] == 1 and stu['id'] == 128 and s == 5:
                    scores.append(dict(exam_id=eid, student_id=stu['id'], class_id=cid, subject_id=s, score=None,
                                       class_rank=None, grade_rank=None, remark='缺考', created_time=created))
                    continue
                if rng.random() < 0.004:      # 极少量缺考
                    scores.append(dict(exam_id=eid, student_id=stu['id'], class_id=cid, subject_id=s, score=None,
                                       class_rank=None, grade_rank=None, remark='缺考', created_time=created))
                    continue
                ratio = min(0.995, max(0.25, stu['ability'] + stu['factor'][s] + shift + gauss(0, 0.05)))
                value = round(ratio * full_score[s])
                by_subject.setdefault(s, {})[stu['id']] = value
                scores.append(dict(exam_id=eid, student_id=stu['id'], class_id=cid, subject_id=s, score=value,
                                   class_rank=None, grade_rank=None, remark=None, created_time=created))
    # 单科排名（年级 / 班级）
    stu_class = {s['id']: s['class_id'] for s in students}
    for s, m in by_subject.items():
        g_rank = ranks(m.items())
        for row in scores:
            if row['exam_id'] == eid and row['subject_id'] == s and row['student_id'] in g_rank:
                row['grade_rank'] = g_rank[row['student_id']]
        for cid in {stu_class[k] for k in m}:
            c_rank = ranks([(k, v) for k, v in m.items() if stu_class[k] == cid])
            for row in scores:
                if row['exam_id'] == eid and row['subject_id'] == s and row['student_id'] in c_rank:
                    row['class_rank'] = c_rank[row['student_id']]
    # 总分
    totals = {}
    for stu_id in stu_class:
        vals = [by_subject[s][stu_id] for s in by_subject if stu_id in by_subject[s]]
        if vals:
            totals[stu_id] = (sum(vals), len(vals))
    g_rank = ranks([(k, v[0]) for k, v in totals.items()])
    for cid in {stu_class[k] for k in totals}:
        c_rank = ranks([(k, totals[k][0]) for k in totals if stu_class[k] == cid])
        for stu_id in totals:
            if stu_class[stu_id] == cid:
                score_totals.append(dict(exam_id=eid, student_id=stu_id, class_id=cid, subject_count=totals[stu_id][1],
                                         total_score=totals[stu_id][0], class_rank=c_rank[stu_id], grade_rank=g_rank[stu_id],
                                         created_time=created))
                exam_rank_cache.setdefault(eid, {})[stu_id] = (c_rank[stu_id], g_rank[stu_id], totals[stu_id][0])

# =====================================================================
# 4. 作业与提交
# =====================================================================
# (班级, 学科, 教师, 标题, 类型, 发布时间, 截止时间, 是否要求上传附件)
HOMEWORK_DEF = [
    (1, 1, 2,  '《劝学》《师说》重点实词虚词整理',       'DAILY',   datetime(2026, 11, 20, 16, 30), datetime(2026, 11, 22, 20, 0), 0),
    (1, 2, 3,  '函数单调性与最值习题（课本P89第1-10题）', 'DAILY',   datetime(2026, 11, 24, 17, 10), datetime(2026, 11, 26, 22, 0), 0),
    (1, 3, 4,  'Unit 5 课文背诵与单词默写（上传录音）',   'DAILY',   datetime(2026, 11, 26, 18, 0),  datetime(2026, 11, 29, 20, 0), 1),
    (1, 4, 5,  '牛顿第二定律实验报告',                    'PRACTICE', datetime(2026, 11, 25, 15, 0),  datetime(2026, 11, 30, 20, 0), 1),
    (1, 5, 6,  '期中考试化学错题订正与反思',              'DAILY',   datetime(2026, 11, 16, 17, 0),  datetime(2026, 11, 18, 22, 0), 0),
    (1, 1, 2,  '主题班会准备：“感恩父母”给父母写一封信',  'PRACTICE', datetime(2026, 11, 21, 10, 0),  datetime(2026, 11, 27, 20, 0), 0),
    (2, 2, 3,  '数列求和专题训练（周末卷）',              'WEEKEND', datetime(2026, 11, 27, 17, 30), datetime(2026, 11, 29, 22, 0), 0),
    (2, 3, 4,  'Unit 5 单元测试卷订正',                   'DAILY',   datetime(2026, 11, 18, 16, 20),  datetime(2026, 11, 20, 22, 0), 0),
    (3, 4, 5,  '匀变速直线运动图像练习',                  'DAILY',   datetime(2026, 11, 26, 16, 0),  datetime(2026, 11, 28, 20, 0), 0),
    (3, 3, 4,  '英语角活动准备：自我介绍短文',            'PRACTICE', datetime(2026, 11, 15, 17, 0),  datetime(2026, 11, 17, 22, 0), 0),
    (4, 1, 11, '《赤壁赋》背诵默写',                      'DAILY',   datetime(2026, 11, 24, 16, 0),  datetime(2026, 11, 28, 22, 0), 0),
]
HW_CONTENT = {
    1: '请同学们对照课下注释，整理两篇课文中的重点实词、虚词与特殊句式，整理在作业本上，周一课上检查。',
    2: '完成课本第89页第1-10题，要求写出完整解题过程，注意定义法与导数方法的规范书写。',
    3: '熟读并背诵 Unit 5 课文第二、三段，默写本单元单词表全部单词；请将课文背诵录音上传至平台。',
    4: '根据本次实验课的数据，完成实验报告，包括实验目的、原理、数据记录与处理、误差分析四个部分，以文档形式上传。',
    5: '将期中考试化学试卷中的错题逐一订正，分析错误原因（知识性/审题/计算），并写出下阶段学习改进措施。',
    6: '结合本周班会主题，给父母写一封不少于400字的信，表达感恩之情，可自愿在班会上分享。',
    7: '完成数列求和周末练习卷，重点掌握裂项相消与错位相减两种方法。',
    8: '订正 Unit 5 单元测试卷中的错题，整理错因并在错题本上归纳本题单元核心词汇。',
    9: '完成匀变速直线运动 x-t 图像与 v-t 图像练习共12题，要求写出图像分析过程。',
    10: '准备一篇1分钟的英文自我介绍，内容包括兴趣爱好与高中学习规划，下周一英语角展示。',
    11: '背诵《赤壁赋》全文，家长可协助听写默写并拍照上传。',
}
LEVELS = ['A', 'B', 'C', 'D']
COMMENTS = {
    'A': ['完成得非常出色，思路清晰，书写规范，继续保持！', '态度认真，质量很高，堪为班级榜样。', '内容完整、见解独到，老师非常满意。'],
    'B': ['完成较好，个别细节还需注意，继续加油。', '整体不错，若能再规范一些步骤会更棒。', '认真完成，尚有提升空间，继续努力。'],
    'C': ['基本完成，但存在明显疏漏，请及时订正。', '态度尚可，正确率有待提高，建议课后复习相关知识点。'],
    'D': ['完成质量较差，请按老师要求重新完成并按时提交。', '内容不完整，请尽快补交并与老师沟通。'],
}

homeworks, submissions = [], []
hid = 0
for cid, s, tid, title, htype, pub, due, upload in HOMEWORK_DEF:
    hid += 1
    closed = due < NOW
    homeworks.append(dict(id=hid, title=title, content=HW_CONTENT[hid], homework_type=htype, class_id=cid, subject_id=s,
                          teacher_id=tid, term_id=CUR_TERM, publish_time=pub, due_time=due, require_upload=upload,
                          status='CLOSED' if closed else 'PUBLISHED', created_time=pub, updated_time=pub))
    for stu in students_of[cid]:
        submit_prob = 0.88 if closed else 0.45
        if rng.random() > submit_prob:
            continue
        late = rng.random() < 0.08 and closed
        if late:
            st = rand_dt(due, due + timedelta(hours=14))
        else:
            st = rand_dt(pub, due)
        sub = dict(homework_id=hid, student_id=stu['id'], content=None, attachments=None, submit_time=st,
                   is_late=int(late), review_status='SUBMITTED', grade_level=None, teacher_comment=None,
                   review_time=None, reviewer_id=None, created_time=st)
        if upload:
            sub['content'] = '已完成，详见附件。'
            ext = 'mp3' if s == 3 else 'docx'
            sub['attachments'] = f'[{{"name":"{stu["real_name"]}-{title[:12]}.{ext}","url":"/upload/demo/demo.{ext}","size":102400}}]'
        else:
            sub['content'] = pick(['已完成全部题目，过程详见作业本。', '已按老师要求完成，请老师检查。',
                                   '已完成，有两道题不太确定，请老师指点。', '全部完成并自查了一遍。'])
        if closed and rng.random() < 0.86:
            r = stu['ability'] + gauss(0, 0.08)
            level = 'A' if r >= 0.80 else 'B' if r >= 0.62 else 'C' if r >= 0.42 else 'D'
            sub.update(review_status='REVIEWED', grade_level=level, teacher_comment=pick(COMMENTS[level]),
                       review_time=rand_dt(due, due + timedelta(days=2)), reviewer_id=tid)
        submissions.append(sub)

# =====================================================================
# 5. 请假申请与审批记录
# =====================================================================
leaves, approvals = [], []
LEAVE_DEF = [
    # (学生ID, 申请人角色, 类型, 开始, 结束, 事由, 状态, 提交时间, 家长确认, 班主任意见, 学校意见)
    (102, 'STUDENT', 'SICK',    datetime(2026, 11, 2, 8),   datetime(2026, 11, 3, 18),  '昨晚开始发烧38.5℃，到医院就诊，医嘱居家休息两天。', 'APPROVED', datetime(2026, 11, 1, 21, 30), datetime(2026, 11, 1, 23, 5), '同意，注意休息，早日康复。', None),
    (125, 'PARENT',  'PERSONAL', datetime(2026, 11, 10, 8),  datetime(2026, 11, 10, 18), '家中祖母七十大寿，需带孩子回乡参加，特此请假一天。', 'APPROVED', datetime(2026, 11, 8, 20, 10), None, '同意，请按时返校。', None),
    (143, 'STUDENT', 'SICK',    datetime(2026, 11, 20, 8),  datetime(2026, 11, 21, 18),  '肠胃炎，医生建议休息观察。', 'APPROVED', datetime(2026, 11, 19, 22, 0), datetime(2026, 11, 19, 22, 40), '同意，注意饮食。', None),
    (108, 'PARENT',  'PERSONAL', datetime(2026, 11, 26, 8),  datetime(2026, 11, 28, 18),  '孩子需参加市青少年宫组织的科技夏令营报到，请假三天。', 'PENDING_TEACHER', datetime(2026, 11, 25, 20, 30), None, None, None),
    (121, 'PARENT',  'SICK',    datetime(2026, 11, 27, 8),  datetime(2026, 12, 2, 18),  '孩子因阑尾炎住院手术，医嘱住院观察及休养一周，附诊断证明。', 'PENDING_SCHOOL', datetime(2026, 11, 26, 9, 15), None, '情况属实，同意请假，请学校审批。', None),
    (157, 'STUDENT', 'OTHER',   datetime(2026, 11, 18, 8),  datetime(2026, 11, 19, 18),  '要参加校外篮球比赛。', 'REJECTED', datetime(2026, 11, 17, 20, 0), datetime(2026, 11, 17, 20, 30), '请提供比赛通知等证明材料后重新提交。', None),
    (162, 'STUDENT', 'PERSONAL', datetime(2026, 11, 5, 8),  datetime(2026, 11, 6, 18),   '家中有事需外出。', 'WITHDRAWN', datetime(2026, 11, 4, 19, 0), datetime(2026, 11, 4, 19, 30), None, None),
    (131, 'PARENT',  'SICK',    datetime(2026, 11, 28, 8),  datetime(2026, 11, 28, 18),  '孩子今早发热，请假一天在家观察。', 'PENDING_TEACHER', datetime(2026, 11, 27, 22, 15), None, None, None),
    (151, 'PARENT',  'SICK',    datetime(2026, 11, 12, 8),  datetime(2026, 11, 13, 18),  '孩子患流行性感冒，医嘱居家隔离两天。', 'APPROVED', datetime(2026, 11, 11, 21, 40), None, '同意，好好休息。', None),
    (105, 'STUDENT', 'PERSONAL', datetime(2026, 11, 6, 8),  datetime(2026, 11, 9, 18),   '赴省城参加青少年信息学奥林匹克联赛复赛，随队出行。', 'APPROVED', datetime(2026, 11, 3, 20, 0), datetime(2026, 11, 3, 21, 10), '情况属实，同意。', '已核验比赛通知，同意请假，注意路途安全。'),
]
stu_by_id = {s['id']: s for s in students}
for i, (sid, arole, ltype, start, end, reason, status, submit, pack, t_opinion, s_opinion) in enumerate(LEAVE_DEF, start=1):
    stu = stu_by_id[sid]
    applicant_id = sid if arole == 'STUDENT' else parent_of[sid]['id']
    ht = head_teacher_of[stu['class_id']]
    need_school = (end - start) > timedelta(hours=72)
    approvals.append(dict(leave_id=i, step=0, approver_id=applicant_id, approver_role=arole, action='SUBMIT',
                          comment=reason, approve_time=submit))
    finished = None
    t_time = submit + timedelta(minutes=40)
    if status == 'WITHDRAWN':
        finished = submit + timedelta(minutes=30)
        approvals.append(dict(leave_id=i, step=1, approver_id=applicant_id, approver_role=arole, action='WITHDRAW',
                              comment='行程取消，撤回申请。', approve_time=finished))
    elif status == 'REJECTED':
        finished = t_time
        approvals.append(dict(leave_id=i, step=1, approver_id=ht, approver_role='TEACHER', action='REJECT',
                              comment=t_opinion, approve_time=t_time))
    elif status == 'PENDING_TEACHER':
        pass
    elif status == 'PENDING_SCHOOL':
        approvals.append(dict(leave_id=i, step=1, approver_id=ht, approver_role='TEACHER', action='APPROVE',
                              comment=t_opinion, approve_time=t_time))
    elif status == 'APPROVED':
        approvals.append(dict(leave_id=i, step=1, approver_id=ht, approver_role='TEACHER', action='APPROVE',
                              comment=t_opinion, approve_time=t_time))
        if need_school:
            finished = t_time + timedelta(hours=14)
            approvals.append(dict(leave_id=i, step=2, approver_id=ADMIN_ID, approver_role='ADMIN', action='APPROVE',
                                  comment=s_opinion, approve_time=finished))
        else:
            finished = t_time
    leaves.append(dict(id=i, leave_no=f'QJ{submit.strftime("%Y%m%d")}{i:04d}', student_id=sid, applicant_id=applicant_id,
                       applicant_role=arole, leave_type=ltype, start_time=start, end_time=end,
                       duration_hours=round((end - start).total_seconds() / 3600, 1), reason=reason, attachments=None,
                       status=status, parent_ack_time=pack, finished_time=finished,
                       created_time=submit, updated_time=finished or submit))

# =====================================================================
# 6. 通知公告与阅读记录
# =====================================================================
NOTICE_DEF = [
    # (标题, 类型, 范围, 目标年级, 目标班级, 发布人, 发布时间, 置顶, 状态, 正文)
    ('2026年秋季学期期中考试安排及家长会通知', 'SCHOOL', 'ALL', None, None, ADMIN_ID, datetime(2026, 11, 5, 9, 0), 1, 'PUBLISHED',
     '各位家长、同学、老师：\n根据学校教学工作安排，本学期期中考试定于2026年11月12日（星期四）至11月13日（星期五）进行，考试范围为开学以来各学科全部教学内容。\n'
     '一、考试安排\n11月12日：语文（8:00-10:00）、物理/历史（10:40-12:00）、外语（14:30-16:30）；\n11月13日：数学（8:00-10:00）、化学/生物/政治/地理（10:40-12:00）。\n'
     '二、家长会安排\n期中考试成绩发布后，学校定于2026年11月21日（星期六）上午9:00召开各班家长会，请家长按时到孩子所在班级教室参加。\n'
     '三、温馨提示\n请家长协助孩子合理安排复习时间，保证充足睡眠；考试期间请提醒孩子携带好考试用品，提前20分钟到达考场。\n\n教务处\n2026年11月5日'),
    ('关于开展“书香校园”读书月活动的通知', 'SCHOOL', 'ALL', None, None, ADMIN_ID, datetime(2026, 11, 10, 10, 0), 0, 'PUBLISHED',
     '为营造良好的校园阅读氛围，学校定于2026年11月15日至12月15日开展“书香校园”读书月活动。\n'
     '活动内容包括：好书推荐分享会、经典诵读比赛、“我与好书”征文、班级图书角评比、亲子共读打卡等。\n'
     '欢迎家长与孩子共同参与“亲子共读21天打卡”活动，每天阅读20分钟并在平台上传读书心得，学校将评选“书香家庭”。\n\n教务处、政教处\n2026年11月10日'),
    ('冬季安全温馨提示：预防流感与交通安全', 'URGENT', 'ALL', None, None, ADMIN_ID, datetime(2026, 11, 20, 16, 0), 1, 'PUBLISHED',
     '各位家长：\n近期气温骤降，流感进入高发季节，为保障孩子健康与安全，请家长配合做好以下几点：\n'
     '1. 提醒孩子注意保暖、勤洗手、多通风，尽量少去人员密集场所；\n2. 孩子如出现发热、咳嗽等症状，请及时就医并通过平台向班主任请假，切勿带病上课；\n'
     '3. 上下学途中遵守交通规则，骑乘电动车须佩戴头盔；\n4. 请于本周内登录平台确认已阅读本通知。\n\n政教处\n2026年11月20日'),
    ('高一年级家长会邀请函', 'GRADE', 'GRADE', '高一', None, ADMIN_ID, datetime(2026, 11, 18, 14, 0), 0, 'PUBLISHED',
     '尊敬的高一学生家长：\n您好！为了加强家校沟通，让您全面了解孩子入学以来的学习与生活情况，高一年级定于2026年11月21日（星期六）上午9:00在各班教室召开家长会。\n'
     '会议议程：1. 年级期中考试情况通报；2. 班主任介绍班级情况；3. 任课教师学法指导；4. 家校交流。\n请家长合理安排时间准时出席，如有特殊情况请提前与班主任联系。\n\n高一年级组\n2026年11月18日'),
    ('高一(1)班期中考试后班级总结与下阶段安排', 'CLASS', 'CLASS', None, 1, 2, datetime(2026, 11, 16, 19, 30), 1, 'PUBLISHED',
     '各位家长：\n期中考试已经结束，感谢各位家长的支持与配合。本次考试班级整体成绩稳中有进，年级前50名共有9人，较十月月考增加2人；同时也有部分同学出现偏科现象。\n'
     '下阶段请家长关注：1. 督促孩子按时完成作业，保持规律作息；2. 针对薄弱学科制定补习计划，任课教师将利用课后服务时间进行辅导；3. 多鼓励、少指责，关注孩子的心理状态。\n'
     '有任何问题欢迎通过平台留言与我沟通。\n\n班主任 王丽\n2026年11月16日'),
    ('高一(1)班秋季研学实践活动通知', 'ACTIVITY', 'CLASS', None, 1, 2, datetime(2026, 11, 8, 15, 0), 0, 'PUBLISHED',
     '各位家长、同学：\n学校定于2026年11月27日组织高一年级秋季研学实践活动，地点为市科技馆与城市规划展览馆。\n'
     '1. 集合时间：11月27日上午7:40校门口集合，下午5:00返校；\n2. 费用：80元/人（含车费、门票、保险），请通过平台确认是否参加；\n3. 请孩子穿运动鞋，自备午餐与饮用水；\n4. 如有特殊情况不能参加，请提前告知班主任。\n\n班主任 王丽\n2026年11月8日'),
    ('高一(2)班家长开放日邀请', 'CLASS', 'CLASS', None, 2, 3, datetime(2026, 11, 19, 17, 0), 0, 'PUBLISHED',
     '各位家长：\n为让家长走进课堂、了解孩子的学习状态，高一(2)班定于2026年12月4日（星期五）上午举办家长开放日活动，欢迎家长报名参加，每人限报一个名额。\n\n班主任 李强\n2026年11月19日'),
    ('高一(3)班英语朗读比赛报名通知', 'ACTIVITY', 'CLASS', None, 3, 4, datetime(2026, 11, 21, 12, 0), 0, 'PUBLISHED',
     '各位同学、家长：\n班级将于12月上旬举办英语朗读比赛，请有意参赛的同学于11月30日前通过平台或向课代表报名，比赛设一、二、三等奖。\n\n英语教师 陈静\n2026年11月21日'),
    ('高一(1)班元旦文艺汇演节目征集', 'CLASS', 'CLASS', None, 1, 2, datetime(2026, 11, 27, 10, 0), 0, 'DRAFT',
     '（草稿）班级计划举办元旦文艺汇演，现面向全体同学征集节目，具体安排另行通知。'),
    ('关于调整冬季作息时间的通知', 'SCHOOL', 'ALL', None, None, ADMIN_ID, datetime(2026, 11, 15, 10, 0), 0, 'WITHDRAWN',
     '（已撤回）自12月1日起调整冬季作息时间……'),
]

users_by_id = {}
for u in [admin] + teachers + students + parents:
    users_by_id[u['id']] = u


def notice_recipients(n):
    """计算通知的接收人（学生、家长、相关教师）"""
    recips = set()
    if n[2] == 'ALL':
        classes = [c[0] for c in CLASS_DEF]
        recips |= {t['id'] for t in teachers}
    elif n[2] == 'GRADE':
        classes = [c[0] for c in CLASS_DEF if c[1] == n[3]]
        recips |= {x['teacher_id'] for x in teaching if x['class_id'] in classes}
    else:
        classes = [n[4]]
        recips |= {x['teacher_id'] for x in teaching if x['class_id'] in classes}
    for cid in classes:
        for stu in students_of[cid]:
            recips.add(stu['id'])
            recips.add(parent_of[stu['id']]['id'])
    return sorted(recips)


notices, notice_reads = [], []
for i, (title, ntype, scope, tgrade, tclass, pub_id, ptime, top, status, content) in enumerate(NOTICE_DEF, start=1):
    n = (title, ntype, scope, tgrade, tclass, pub_id, ptime, top, status, content)
    notices.append(dict(id=i, title=title, content=content, notice_type=ntype, scope_type=scope, target_grade=tgrade,
                        target_class_id=tclass, publisher_id=pub_id, publish_time=ptime if status != 'DRAFT' else None,
                        is_top=top, status=status, attachments=None, created_time=ptime, updated_time=ptime))
    if status == 'PUBLISHED':
        for uid in notice_recipients(n):
            if rng.random() < 0.82:
                notice_reads.append(dict(notice_id=i, user_id=uid, read_time=rand_dt(ptime, min(NOW, ptime + timedelta(days=2)))))

# =====================================================================
# 7. 成长档案与学期评语
# =====================================================================
MORAL = [('主动帮助同学补习数学', '利用课余时间耐心为班级同学讲解数学题，持续两周，受到同学好评。'),
         ('担任班级图书角管理员', '负责图书角日常整理与借阅登记，工作认真负责，图书角秩序井然。'),
         ('运动会期间主动维持班级秩序', '在校运动会期间主动承担班级后勤与秩序维护工作。')]
ACADEMIC = [('课堂表现优秀', '课堂上积极举手发言，思维活跃，作业质量高，多次被任课教师表扬。'),
            ('学习态度端正，进步明显', '近期学习状态良好，课堂专注度与作业完成质量均有明显提升。')]
HEALTH = [('校运动会男子100米第2名', '在校秋季运动会男子100米决赛中获得年级第二名。'),
          ('体质健康测试总分良好', '本学期体质健康测试总分85分，评定等级为良好。'),
          ('坚持课间跑操，出勤率100%', '本学期课间跑操全勤，精神面貌良好。')]
ART = [('校园艺术节合唱比赛担任领唱', '代表班级参加校园艺术节合唱比赛并担任领唱，获年级二等奖。'),
       ('班级黑板报设计获年级一等奖', '作为班级宣传小组成员参与黑板报设计，作品获年级一等奖。')]
PRACTICE = [('参加社区图书馆志愿服务', '周末参加社区图书馆志愿服务累计4小时，负责图书整理与读者引导。'),
            ('秋季研学活动担任小组长', '在研学活动中担任学习小组组长，组织组员完成研学任务并汇报。')]
HONOR = [('荣获校“学习之星”称号', '在期中考试中成绩优异，被评为学校“学习之星”。'),
         ('荣获“年级进步之星”', '期中考试年级排名较上次考试大幅提升，被评为“年级进步之星”。'),
         ('校级三好学生', '德智体全面发展，被评为校级三好学生。')]
POOL = {'MORAL': MORAL, 'ACADEMIC': ACADEMIC, 'HEALTH': HEALTH, 'ART': ART, 'PRACTICE': PRACTICE, 'HONOR': HONOR}
CATEGORY_NAME = {'MORAL': '思想品德', 'ACADEMIC': '学业水平', 'HEALTH': '身心健康', 'ART': '艺术素养',
                 'PRACTICE': '社会实践', 'HONOR': '获奖荣誉'}

growth = []
gid = 0
term2_rank = exam_rank_cache.get(2, {})


def teachers_of_class(cid):
    return sorted({x['teacher_id'] for x in teaching if x['class_id'] == cid})


for cid, grade, no, year, prefix, cnt in CLASS_DEF:
    for stu in students_of[cid]:
        if cid == 1:
            count = rng.randint(3, 5)
        else:
            count = rng.randint(1, 2)
        cats = rng.sample(list(POOL), count)
        if stu['id'] in term2_rank:
            c_rank, g_rank, total = term2_rank[stu['id']]
            if g_rank <= 15 and 'HONOR' not in cats:
                cats[0] = 'HONOR'
            if cid == 1:
                cats.append('ACADEMIC')
                gid += 1
                growth.append(dict(student_id=stu['id'], class_id=cid, category='ACADEMIC',
                                   title=f'期中考试班级第{c_rank}名、年级第{g_rank}名',
                                   content=f'期中考试总分{int(total)}分，位列班级第{c_rank}名、年级第{g_rank}名。',
                                   record_date=date(2026, 11, 16), term_id=CUR_TERM,
                                   recorder_id=head_teacher_of[cid], attachments=None,
                                   created_time=datetime(2026, 11, 16, 20, 0)))
        for cat in cats:
            gid += 1
            title, content = pick(POOL[cat])
            d = rand_dt(datetime(2026, 9, 5), datetime(2026, 11, 25))
            growth.append(dict(student_id=stu['id'], class_id=cid, category=cat, title=title, content=content,
                               record_date=d.date(), term_id=CUR_TERM, recorder_id=pick(teachers_of_class(cid)),
                               attachments=None, created_time=d.replace(hour=20, minute=0, second=0)))

COMMENT_TPL = [
    '{name}同学本学期学习态度端正，尊敬师长，团结同学，能积极参加班级和学校组织的各项活动。学习上较为刻苦，',
    '{name}同学性格开朗，乐于助人，担任班级工作时认真负责，深受同学欢迎。学习上',
    '{name}同学为人诚恳，待人礼貌，能自觉遵守校纪校规。课堂上',
]
COMMENT_TAIL = {
    1: '能够认真听讲、按时完成作业，成绩稳定。希望今后能更加大胆地表达自己的见解，争取更大进步。',
    2: '基础扎实，接受能力强，成绩优秀。希望保持谦虚谨慎的态度，在薄弱学科上再下功夫，全面发展。',
    3: '有一定的学习潜力，但主动性有待加强。希望今后能合理安排时间，提高课堂效率，遇到问题及时向老师请教。',
}
term_comments = []
for stu in students_of[4]:
    ability = stu['ability']
    kind = 2 if ability >= 0.75 else 1 if ability >= 0.55 else 3
    body = pick(COMMENT_TPL).format(name=stu['real_name'])
    if body.endswith('学习上') or body.endswith('课堂上'):
        body += COMMENT_TAIL[kind]
    else:
        body += '成绩' + ('优秀稳定' if kind == 2 else '稳步提升' if kind == 1 else '仍有较大提升空间') + '。' + COMMENT_TAIL[kind]
    term_comments.append(dict(student_id=stu['id'], term_id=1, teacher_id=head_teacher_of[4], content=body,
                              status='PUBLISHED', publish_time=datetime(2026, 7, 3, 16, 0),
                              created_time=datetime(2026, 7, 1, 10, 0)))
# 高一(1)班：当前学期的评语草稿（未发布，家长不可见）
for stu in students_of[1][:5]:
    term_comments.append(dict(student_id=stu['id'], term_id=CUR_TERM, teacher_id=head_teacher_of[1],
                              content=f'{stu["real_name"]}同学入学以来适应良好……（评语草稿，尚未发布）',
                              status='DRAFT', publish_time=None, created_time=datetime(2026, 11, 26, 21, 0)))

# =====================================================================
# 8. 互动留言
# =====================================================================
P, T = 'PARENT', 'TEACHER'
THREAD_DEF = [
    # (家长(学生ID), 教师ID, 分类, 主题, [(发送人角色, 内容, 时间)], 是否关闭)
    (103, 2,  'CONSULT', '关于孩子最近数学成绩下滑的咨询', [
        (P, '王老师您好，孩子十月月考数学只考了86分，比入学摸底低了不少，孩子情绪也有些低落，请问我们在家该怎么帮助他？', datetime(2026, 11, 22, 20, 10)),
        (T, '您好！孩子基础其实不错，主要是函数这一章概念理解不到位。我已安排他每周三课后服务来办公室答疑，家里可以督促他把错题重做一遍。', datetime(2026, 11, 23, 9, 15)),
        (P, '太感谢了，我们一定配合。孩子回家说您找他谈过以后轻松多了。', datetime(2026, 11, 23, 21, 0))], False),
    (112, 3,  'THANKS',  '感谢李老师课后耐心辅导', [
        (P, '李老师，孩子这次数学考了128分，特别开心，一直说要谢谢您课后给他讲题。', datetime(2026, 11, 16, 19, 30)),
        (T, '这是孩子自己努力的结果，他最近练习做得很认真，继续保持！', datetime(2026, 11, 17, 10, 0))], True),
    (118, 2,  'OTHER',   '关于运动会入场式训练安排的沟通', [
        (T, '家长您好，孩子入选了班级运动会入场式方阵，本周三、周五放学后需训练40分钟，请知悉并确认孩子能否参加。', datetime(2026, 11, 10, 14, 20)),
        (P, '可以的，孩子很愿意参加，我们会按时接他。', datetime(2026, 11, 10, 18, 40)),
        (T, '好的，感谢家长的支持！', datetime(2026, 11, 10, 19, 0))], False),
    (127, 3,  'SUGGEST', '建议：班级图书角增加科普读物', [
        (P, '李老师您好，建议班级图书角多添置一些科普类书籍，孩子们对科技类内容很感兴趣。', datetime(2026, 11, 9, 20, 5)),
        (T, '感谢您的建议！班会课上我征求了同学们的意见，大家都很赞成。', datetime(2026, 11, 10, 9, 30)),
        (P, '家里有一些全新的科普杂志，可以捐给班级。', datetime(2026, 11, 10, 20, 0)),
        (T, '太好了，代表同学们谢谢您！', datetime(2026, 11, 11, 8, 50))], False),
    (146, 4,  'HELP',    '孩子反映作业量偏大，希望了解情况', [
        (P, '陈老师您好，孩子最近常常写到晚上11点多，想了解一下最近各科作业量是否偏大？', datetime(2026, 11, 24, 21, 15))], False),
    (104, 5,  'CONSULT', '物理实验课安全事项咨询', [
        (P, '赵老师您好，听说下周物理实验课要用到电源设备，请问需要给孩子准备什么吗？', datetime(2026, 11, 18, 19, 0)),
        (T, '您好，学校会统一提供护目镜和实验器材，孩子只需带好实验报告册即可。谢谢家长细心。', datetime(2026, 11, 18, 20, 10)),
        (P, '好的，谢谢老师！', datetime(2026, 11, 18, 20, 30))], False),
    (171, 11, 'CONSULT', '高二选科分班相关咨询', [
        (P, '何老师您好，关于选科分班，孩子物化生和历史方向都比较犹豫，想听听老师的建议。', datetime(2026, 11, 20, 18, 30)),
        (T, '您好，孩子的物理和历史成绩都不错，建议结合兴趣与未来专业方向综合考虑，周五下午方便的话可以到校面谈。', datetime(2026, 11, 21, 9, 0))], False),
    (135, 6,  'CONSULT', '请假期间化学课进度如何补上', [
        (P, '孙老师您好，孩子这几天生病请假，落下了一节化学课，请问需要怎么补？', datetime(2026, 11, 26, 20, 40))], False),
]
threads, replies = [], []
for i, (sid, tid, cat, title, msgs, closed) in enumerate(THREAD_DEF, start=1):
    stu = stu_by_id[sid]
    last_role = msgs[-1][0]
    status = 'CLOSED' if closed else ('OPEN' if last_role == P else 'REPLIED')
    parent_unread = sum(1 for m in msgs[::-1] if m[0] == T) if last_role == T else 0
    teacher_unread = sum(1 for m in msgs[::-1] if m[0] == P) if last_role == P else 0
    threads.append(dict(id=i, title=title, category=cat, class_id=stu['class_id'], student_id=sid,
                        parent_id=parent_of[sid]['id'], teacher_id=tid, creator_role=msgs[0][0], status=status,
                        parent_unread=parent_unread, teacher_unread=teacher_unread, last_reply_time=msgs[-1][2],
                        last_sender_id=parent_of[sid]['id'] if last_role == P else tid, created_time=msgs[0][2],
                        updated_time=msgs[-1][2]))
    for role, content, t in msgs:
        replies.append(dict(thread_id=i, sender_id=parent_of[sid]['id'] if role == P else tid, sender_role=role,
                            content=content, attachments=None, created_time=t))

# =====================================================================
# 9. 站内消息
# =====================================================================
notifications = []


def notify(user_id, ntype, title, content, link, biz_id=None, t=None, read=False):
    t = t or NOW - timedelta(hours=rng.randint(1, 48))
    notifications.append(dict(user_id=user_id, title=title, content=content, notif_type=ntype, biz_id=biz_id, link=link,
                              is_read=int(read), read_time=t + timedelta(minutes=5) if read else None, created_time=t))


for stu in students_of[1]:
    notify(stu['id'], 'HOMEWORK', '新作业：Unit 5 课文背诵与单词默写（上传录音）',
           '英语教师 陈静 布置了新作业，截止时间：11月29日 20:00', '/student/homework', 3, datetime(2026, 11, 26, 18, 0))
    notify(parent_of[stu['id']]['id'], 'HOMEWORK', '孩子有新作业',
           '英语教师 陈静 布置了新作业「Unit 5 课文背诵与单词默写（上传录音）」', '/parent/homework', 3, datetime(2026, 11, 26, 18, 0))
notify(2, 'LEAVE', '待审批提醒', '您有 1 条请假申请待审批（学生：{0}）'.format(stu_by_id[108]['real_name']), '/teacher/leave', 4,
       datetime(2026, 11, 25, 20, 30))
notify(2, 'MESSAGE', '收到家长留言', '家长留言：「关于孩子最近数学成绩下滑的咨询」', '/teacher/message', 1, datetime(2026, 11, 22, 20, 10))
notify(3, 'LEAVE', '待审批提醒', '您有 1 条请假申请待审批（学生：{0}）'.format(stu_by_id[131]['real_name']), '/teacher/leave', 8,
       datetime(2026, 11, 27, 22, 15))
notify(ADMIN_ID, 'LEAVE', '待学校审批', '学生 {0} 的长期请假申请已由班主任同意，请学校审批。'.format(stu_by_id[121]['real_name']),
       '/admin/leave', 5, datetime(2026, 11, 26, 10, 0))
notify(stu_by_id[102]['id'], 'LEAVE', '请假审批结果通知', '您的请假申请（QJ202611010001）已通过。', '/student/leave', 1,
       datetime(2026, 11, 1, 22, 10))
notify(stu_by_id[157]['id'], 'LEAVE', '请假审批结果通知', '您的请假申请已被班主任驳回，意见：请提供比赛通知等证明材料后重新提交。',
       '/student/leave', 6, datetime(2026, 11, 17, 20, 30))
notify(stu_by_id[121]['id'], 'SCORE', '期中考试成绩已发布', '期中考试成绩已发布，请及时查看。', '/student/score', 2,
       datetime(2026, 11, 15, 18, 0))

# =====================================================================
# 10. 输出 SQL 文件
# =====================================================================
parts = [
    "-- =====================================================================\n"
    "--  基于Web的高中家校协同智慧互通平台\n"
    "--  脚本（二）：演示数据  demo_data.sql\n"
    "--  由 scripts/gen_demo_data.py 生成，请勿手工修改；重新生成：python scripts/gen_demo_data.py\n"
    "--  所有演示账号密码均为：123456\n"
    "-- =====================================================================\n\n"
    "USE home_school_platform;\nSET NAMES utf8mb4;\n",
    insert('sys_user', ['id', 'username', 'password', 'real_name', 'role', 'gender', 'phone', 'email', 'avatar', 'student_no',
                        'class_id', 'student_id', 'status', 'remark', 'last_login_time'],
            [dict(u, status=u.get('status', 1)) for u in [admin] + teachers + students + parents]),
    insert('clazz', ['id', 'class_name', 'grade_name', 'class_no', 'enrollment_year', 'head_teacher_id', 'classroom', 'status', 'remark',
                     'created_time'], [dict(c, remark=None, created_time=datetime(2026, 8, 25, 9, 0)) for c in clazz_rows]),
    insert('subject', ['id', 'subject_name', 'full_score', 'sort_order', 'status'], subject_rows),
    insert('term', ['id', 'term_name', 'school_year', 'term_type', 'start_date', 'end_date', 'is_current'], terms),
    insert('teacher_subject_class', ['teacher_id', 'subject_id', 'class_id'], teaching),
    insert('exam', ['id', 'exam_name', 'term_id', 'grade_name', 'exam_type', 'exam_date', 'status', 'description', 'created_by',
                    'created_time'],
            [dict(e, created_time=datetime.combine(e['exam_date'] - timedelta(days=7), datetime.min.time()) + timedelta(hours=10))
             for e in exams]),
    insert('score', ['exam_id', 'student_id', 'class_id', 'subject_id', 'score', 'class_rank', 'grade_rank', 'remark', 'created_time'], scores),
    insert('score_total', ['exam_id', 'student_id', 'class_id', 'subject_count', 'total_score', 'class_rank', 'grade_rank', 'created_time'],
           score_totals),
    insert('homework', ['id', 'title', 'content', 'homework_type', 'class_id', 'subject_id', 'teacher_id', 'term_id', 'publish_time',
                        'due_time', 'require_upload', 'status', 'attachments', 'created_time'], homeworks),
    insert('homework_submission', ['homework_id', 'student_id', 'content', 'attachments', 'submit_time', 'is_late', 'review_status',
                                   'grade_level', 'teacher_comment', 'review_time', 'reviewer_id', 'created_time'], submissions),
    insert('leave_request', ['id', 'leave_no', 'student_id', 'applicant_id', 'applicant_role', 'leave_type', 'start_time', 'end_time',
                             'duration_hours', 'reason', 'attachments', 'status', 'parent_ack_time', 'finished_time', 'created_time',
                             'updated_time'], leaves),
    insert('leave_approval', ['leave_id', 'step', 'approver_id', 'approver_role', 'action', 'comment', 'approve_time'], approvals),
    insert('notice', ['id', 'title', 'content', 'notice_type', 'scope_type', 'target_grade', 'target_class_id', 'publisher_id',
                      'publish_time', 'is_top', 'status', 'attachments', 'created_time', 'updated_time'], notices),
    insert('notice_read', ['notice_id', 'user_id', 'read_time'], notice_reads),
    insert('growth_record', ['student_id', 'class_id', 'category', 'title', 'content', 'record_date', 'term_id', 'recorder_id',
                             'attachments', 'created_time'], growth),
    insert('term_comment', ['student_id', 'term_id', 'teacher_id', 'content', 'status', 'publish_time', 'created_time'], term_comments),
    insert('message_thread', ['id', 'title', 'category', 'class_id', 'student_id', 'parent_id', 'teacher_id', 'creator_role', 'status',
                              'parent_unread', 'teacher_unread', 'last_reply_time', 'last_sender_id', 'created_time', 'updated_time'],
            threads),
    insert('message_reply', ['thread_id', 'sender_id', 'sender_role', 'content', 'attachments', 'created_time'], replies),
    insert('notification', ['user_id', 'title', 'content', 'notif_type', 'biz_id', 'link', 'is_read', 'read_time', 'created_time'],
           notifications),
]

with open(OUT, 'w', encoding='utf-8', newline='\n') as f:
    f.write('\n'.join(parts))

sys.stdout.reconfigure(encoding='utf-8')
print('已生成:', os.path.normpath(OUT))
print('用户：管理员1 教师%d 学生%d 家长%d' % (len(teachers), len(students), len(parents)))
print('成绩：%d 条  作业：%d  作业提交：%d  请假：%d  通知：%d  成长档案：%d  留言主题：%d' %
      (len(scores), len(homeworks), len(submissions), len(leaves), len(notices), len(growth), len(threads)))
