package com.score.service;

import com.score.dao.ScoreAuditDao;
import com.score.dao.ScoreDao;
import com.score.dao.SubjectDao;
import com.score.dao.UserDao;
import com.score.entity.Score;
import com.score.entity.ScoreAudit;
import com.score.entity.StudentRank;
import com.score.entity.StudentSummary;
import com.score.entity.Subject;
import com.score.entity.SubjectStat;
import com.score.entity.User;
import com.score.exception.BusinessException;
import com.score.exception.ForbiddenException;
import com.score.util.CsvUtil;
import com.score.util.DBUtil;
import com.score.util.TextUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 成绩业务逻辑层：参数解析与校验、统计与排名计算、带事务的写操作、审计留痕。
 * <p>
 * 写操作（新增 / 修改 / 作废 / 恢复）均在同一数据库事务内完成“校验 → 变更成绩 → 写审计”，
 * 任一步失败整体回滚，保证成绩与审计记录始终一致。
 * </p>
 */
public class ScoreService {

    /** 分数下限 */
    public static final BigDecimal MIN_SCORE = new BigDecimal("0");

    /** 分数上限 */
    public static final BigDecimal MAX_SCORE = new BigDecimal("100");

    /** 原因文本最大长度（与 score_audit.reason 字段长度一致） */
    public static final int MAX_REASON_LENGTH = 200;

    /** 列表每页条数 */
    public static final int DEFAULT_PAGE_SIZE = 10;

    /** 审计记录默认最多查询条数 */
    private static final int AUDIT_LIMIT = 200;

    /** 允许的最早考试日期 */
    private static final LocalDate EARLIEST_EXAM_DATE = LocalDate.of(2000, 1, 1);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final ScoreDao scoreDao;
    private final SubjectDao subjectDao;
    private final UserDao userDao;
    private final ScoreAuditDao auditDao;
    private final ConnectionProvider connectionProvider;

    /**
     * 生产构造：使用真实 DAO 与 DBUtil 连接。
     */
    public ScoreService() {
        this(new ScoreDao(), new SubjectDao(), new UserDao(), new ScoreAuditDao(), new ConnectionProvider() {
            @Override
            public Connection getConnection() throws SQLException {
                return DBUtil.getConnection();
            }
        });
    }

    /**
     * 供单元测试注入替身（依赖注入，避免测试依赖真实 MySQL）。
     */
    ScoreService(ScoreDao scoreDao, SubjectDao subjectDao, UserDao userDao,
                 ScoreAuditDao auditDao, ConnectionProvider connectionProvider) {
        this.scoreDao = scoreDao;
        this.subjectDao = subjectDao;
        this.userDao = userDao;
        this.auditDao = auditDao;
        this.connectionProvider = connectionProvider;
    }

    // ==================================================================
    // 一、查询
    // ==================================================================

    /**
     * 查询教师任教的全部科目。
     */
    public List<Subject> listSubjects(final long teacherId) throws SQLException {
        return withConnection(new ConnectionWork<List<Subject>>() {
            @Override
            public List<Subject> run(Connection conn) throws SQLException {
                return subjectDao.findByTeacherId(conn, teacherId);
            }
        });
    }

    /**
     * 查询全部启用状态的学生（下拉框用）。
     */
    public List<User> listStudents() throws SQLException {
        return withConnection(new ConnectionWork<List<User>>() {
            @Override
            public List<User> run(Connection conn) throws SQLException {
                return userDao.findAllActiveStudents(conn);
            }
        });
    }

    /**
     * 查询当前教师数据范围内的成绩明细（含科目、状态、关键字筛选）。
     *
     * @param teacherId 当前登录教师 id
     * @param subjectId 科目 id，可为 null
     * @param keyword   关键字，可为空
     * @param status    状态 NORMAL / VOID / 空（全部）
     * @return 成绩列表
     * @throws SQLException       数据库异常
     * @throws ForbiddenException 指定了非本人任教的科目
     */
    public List<Score> listScores(final long teacherId, final Long subjectId, String keyword, String status)
            throws SQLException {
        if (subjectId != null) {
            Subject subject = withConnection(new ConnectionWork<Subject>() {
                @Override
                public Subject run(Connection conn) throws SQLException {
                    return subjectDao.findById(conn, subjectId);
                }
            });
            if (subject == null) {
                throw new BusinessException("筛选的科目不存在，请重新选择。");
            }
            if (subject.getTeacherId() != teacherId) {
                throw new ForbiddenException("只能查看本人任教科目的成绩。");
            }
        }
        final String keywordFilter = TextUtil.isBlank(keyword) ? null : keyword.trim();
        final String statusFilter = normalizeStatus(status);
        return withConnection(new ConnectionWork<List<Score>>() {
            @Override
            public List<Score> run(Connection conn) throws SQLException {
                return scoreDao.findByTeacher(conn, teacherId, subjectId, keywordFilter, statusFilter);
            }
        });
    }

    /**
     * 分页包装：教学规模下在 Java 侧切片，页码越界自动夹到合法范围。
     */
    public PageSlice<Score> paginate(List<Score> all, int pageNo, int pageSize) {
        List<Score> source = all == null ? new ArrayList<Score>() : all;
        int total = source.size();
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : pageSize;
        int totalPages = Math.max(1, (total + size - 1) / size);
        int page = Math.min(Math.max(pageNo, 1), totalPages);
        int from = Math.min((page - 1) * size, total);
        int to = Math.min(from + size, total);
        return new PageSlice<Score>(new ArrayList<Score>(source.subList(from, to)), page, size, total, totalPages);
    }

    /**
     * 查询本人任教范围内的一条成绩（编辑回填、越权校验用）。
     */
    public Score getOwnedScore(final long scoreId, final long teacherId) throws SQLException {
        Score score = withConnection(new ConnectionWork<Score>() {
            @Override
            public Score run(Connection conn) throws SQLException {
                return scoreDao.findById(conn, scoreId);
            }
        });
        if (score == null) {
            throw new BusinessException("成绩记录不存在，可能已被删除，请刷新列表后重试。");
        }
        if (score.getSubjectTeacherId() != teacherId) {
            throw new ForbiddenException("无权查看或操作其他教师任教科目的成绩。");
        }
        return score;
    }

    /**
     * 查询某教师任教科目下的审计记录（按时间倒序，最多 200 条）。
     */
    public List<ScoreAudit> listAuditRecords(final long teacherId) throws SQLException {
        return withConnection(new ConnectionWork<List<ScoreAudit>>() {
            @Override
            public List<ScoreAudit> run(Connection conn) throws SQLException {
                return auditDao.findByTeacher(conn, teacherId, AUDIT_LIMIT);
            }
        });
    }

    /**
     * 查询学生本人的有效成绩明细。
     */
    public List<Score> listStudentScores(final long studentId) throws SQLException {
        return withConnection(new ConnectionWork<List<Score>>() {
            @Override
            public List<Score> run(Connection conn) throws SQLException {
                return scoreDao.findNormalByStudentId(conn, studentId);
            }
        });
    }

    /**
     * 查询学生个人成绩汇总。
     */
    public StudentSummary getStudentSummary(final long studentId) throws SQLException {
        return withConnection(new ConnectionWork<StudentSummary>() {
            @Override
            public StudentSummary run(Connection conn) throws SQLException {
                User user = userDao.findById(conn, studentId);
                if (user == null || !user.isStudent()) {
                    throw new BusinessException("学生信息不存在，请联系任课教师核对账号。");
                }
                List<Score> scores = scoreDao.findNormalByStudentId(conn, studentId);
                return summarizeStudent(user, scores);
            }
        });
    }

    // ==================================================================
    // 二、写操作（事务：校验 → 变更成绩 → 写审计）
    // ==================================================================

    /**
     * 新增成绩。
     *
     * @param teacher       当前登录教师
     * @param studentIdText 表单：学生 id
     * @param subjectIdText 表单：科目 id
     * @param scoreText     表单：分数
     * @param examDateText  表单：考试日期 yyyy-MM-dd
     * @return 新成绩 id
     * @throws SQLException 数据库异常
     */
    public long createScore(final User teacher, String studentIdText, String subjectIdText,
                            String scoreText, String examDateText) throws SQLException {
        final long studentId = parseId(studentIdText, "学生");
        final long subjectId = parseId(subjectIdText, "科目");
        final BigDecimal value = parseScore(scoreText);
        final LocalDate examDate = parseExamDate(examDateText);

        return inTransaction(new ConnectionWork<Long>() {
            @Override
            public Long run(Connection conn) throws SQLException {
                User student = userDao.findById(conn, studentId);
                if (student == null || !student.isStudent() || !student.isActive()) {
                    throw new BusinessException("所选学生不存在或已停用，请重新选择。");
                }
                Subject subject = subjectDao.findById(conn, subjectId);
                if (subject == null) {
                    throw new BusinessException("所选科目不存在，请重新选择。");
                }
                if (subject.getTeacherId() != teacher.getId()) {
                    throw new ForbiddenException("只能录入本人任教科目的成绩。");
                }
                Score duplicate = scoreDao.findByStudentSubjectDate(conn, studentId, subjectId, examDate);
                if (duplicate != null) {
                    String state = duplicate.isNormal() ? "有效" : "已作废，可到列表恢复";
                    throw new BusinessException("该学生此科目在 " + examDate + " 已有成绩记录（" + state
                            + "），不能重复录入。");
                }
                Score entity = new Score();
                entity.setStudentId(studentId);
                entity.setSubjectId(subjectId);
                entity.setScore(value);
                entity.setExamDate(examDate);
                entity.setCreatedBy(Long.valueOf(teacher.getId()));

                long newId;
                try {
                    newId = scoreDao.insert(conn, entity);
                } catch (SQLIntegrityConstraintViolationException e) {
                    throw new BusinessException("该学生此科目在 " + examDate + " 已有成绩记录，请刷新列表确认。");
                }

                ScoreAudit audit = new ScoreAudit();
                audit.setScoreId(newId);
                audit.setAction(ScoreAudit.ACTION_CREATE);
                audit.setNewScore(value);
                audit.setNewExamDate(examDate);
                audit.setNewStatus(Score.STATUS_NORMAL);
                audit.setReason("新增录入");
                audit.setOperatorId(teacher.getId());
                audit.setOperatorName(teacher.getRealName());
                auditDao.insert(conn, audit);
                return Long.valueOf(newId);
            }
        }).longValue();
    }

    /**
     * 修改成绩（分数 / 考试日期），必须填写修改原因。
     */
    public void updateScore(final User teacher, String scoreIdText, String scoreText,
                            String examDateText, String reasonText) throws SQLException {
        final long scoreId = parseId(scoreIdText, "成绩");
        final BigDecimal newScore = parseScore(scoreText);
        final LocalDate newDate = parseExamDate(examDateText);
        final String reason = checkReason(reasonText, "修改");

        inTransaction(new ConnectionWork<Void>() {
            @Override
            public Void run(Connection conn) throws SQLException {
                Score current = loadOwnedForWrite(conn, scoreId, teacher);
                if (current.isVoid()) {
                    throw new BusinessException("已作废的成绩不能修改，如需更正请先恢复。");
                }
                boolean scoreChanged = current.getScore().compareTo(newScore) != 0;
                boolean dateChanged = !current.getExamDate().equals(newDate);
                if (!scoreChanged && !dateChanged) {
                    throw new BusinessException("分数与考试日期均未变化，无需保存。");
                }
                if (dateChanged) {
                    Score duplicate = scoreDao.findByStudentSubjectDate(conn, current.getStudentId(),
                            current.getSubjectId(), newDate);
                    if (duplicate != null && duplicate.getId() != current.getId()) {
                        throw new BusinessException("该学生此科目在 " + newDate + " 已有成绩记录，不能改到该日期。");
                    }
                }
                int rows;
                try {
                    rows = scoreDao.updateScore(conn, scoreId, newScore, newDate);
                } catch (SQLIntegrityConstraintViolationException e) {
                    throw new BusinessException("保存失败：该学生此科目在该日期已有成绩记录。");
                }
                if (rows != 1) {
                    throw new BusinessException("保存失败：成绩状态已发生变化，请刷新列表后重试。");
                }

                ScoreAudit audit = new ScoreAudit();
                audit.setScoreId(scoreId);
                audit.setAction(ScoreAudit.ACTION_UPDATE);
                audit.setOldScore(current.getScore());
                audit.setNewScore(newScore);
                audit.setOldExamDate(current.getExamDate());
                audit.setNewExamDate(newDate);
                audit.setOldStatus(Score.STATUS_NORMAL);
                audit.setNewStatus(Score.STATUS_NORMAL);
                audit.setReason(reason);
                audit.setOperatorId(teacher.getId());
                audit.setOperatorName(teacher.getRealName());
                auditDao.insert(conn, audit);
                return null;
            }
        });
    }

    /**
     * 作废成绩（NORMAL → VOID），必须填写作废原因。
     */
    public void voidScore(final User teacher, String scoreIdText, String reasonText) throws SQLException {
        changeStatus(teacher, scoreIdText, reasonText, true);
    }

    /**
     * 恢复成绩（VOID → NORMAL），必须填写恢复原因。
     */
    public void restoreScore(final User teacher, String scoreIdText, String reasonText) throws SQLException {
        changeStatus(teacher, scoreIdText, reasonText, false);
    }

    private void changeStatus(final User teacher, String scoreIdText, String reasonText, final boolean toVoid)
            throws SQLException {
        final long scoreId = parseId(scoreIdText, "成绩");
        final String reason = checkReason(reasonText, toVoid ? "作废" : "恢复");
        final String fromStatus = toVoid ? Score.STATUS_NORMAL : Score.STATUS_VOID;
        final String toStatus = toVoid ? Score.STATUS_VOID : Score.STATUS_NORMAL;

        inTransaction(new ConnectionWork<Void>() {
            @Override
            public Void run(Connection conn) throws SQLException {
                Score current = loadOwnedForWrite(conn, scoreId, teacher);
                if (!fromStatus.equals(current.getStatus())) {
                    throw new BusinessException(toVoid ? "该成绩已是作废状态，无需重复作废。"
                            : "该成绩当前为有效状态，无需恢复。");
                }
                int rows = scoreDao.updateStatus(conn, scoreId, fromStatus, toStatus);
                if (rows != 1) {
                    throw new BusinessException("操作失败：成绩状态已被其他操作改变，请刷新列表后重试。");
                }

                ScoreAudit audit = new ScoreAudit();
                audit.setScoreId(scoreId);
                audit.setAction(toVoid ? ScoreAudit.ACTION_VOID : ScoreAudit.ACTION_RESTORE);
                audit.setOldScore(current.getScore());
                audit.setNewScore(current.getScore());
                audit.setOldExamDate(current.getExamDate());
                audit.setNewExamDate(current.getExamDate());
                audit.setOldStatus(fromStatus);
                audit.setNewStatus(toStatus);
                audit.setReason(reason);
                audit.setOperatorId(teacher.getId());
                audit.setOperatorName(teacher.getRealName());
                auditDao.insert(conn, audit);
                return null;
            }
        });
    }

    private Score loadOwnedForWrite(Connection conn, long scoreId, User teacher) throws SQLException {
        Score current = scoreDao.findById(conn, scoreId);
        if (current == null) {
            throw new BusinessException("成绩记录不存在，可能已被删除，请刷新列表后重试。");
        }
        if (current.getSubjectTeacherId() != teacher.getId()) {
            throw new ForbiddenException("无权操作其他教师任教科目的成绩。");
        }
        return current;
    }

    // ==================================================================
    // 三、统计与排名（纯 Java 循环，不使用 SQL 聚合函数）
    // ==================================================================

    /**
     * 按科目统计有效成绩：人数、平均分、及格人数、及格率、最高分、最低分。
     * 只统计 status = NORMAL 的记录，已作废成绩不计入。
     *
     * @param scores 成绩明细（可混合有效与作废）
     * @return 每个科目一条统计，顺序与科目在明细中首次出现的顺序一致
     */
    public List<SubjectStat> buildSubjectStats(List<Score> scores) {
        Map<Long, List<Score>> grouped = new LinkedHashMap<Long, List<Score>>();
        if (scores != null) {
            for (Score s : scores) {
                if (s == null || !s.isNormal()) {
                    continue;
                }
                List<Score> bucket = grouped.get(Long.valueOf(s.getSubjectId()));
                if (bucket == null) {
                    bucket = new ArrayList<Score>();
                    grouped.put(Long.valueOf(s.getSubjectId()), bucket);
                }
                bucket.add(s);
            }
        }
        List<SubjectStat> stats = new ArrayList<SubjectStat>();
        for (Map.Entry<Long, List<Score>> entry : grouped.entrySet()) {
            List<Score> bucket = entry.getValue();
            Score first = bucket.get(0);
            int count = bucket.size();
            double sum = 0.0;
            double max = Double.NEGATIVE_INFINITY;
            double min = Double.POSITIVE_INFINITY;
            int passCount = 0;
            for (Score s : bucket) {
                double v = s.getScore().doubleValue();
                sum += v;
                if (v >= Score.PASS_LINE) {
                    passCount++;
                }
                if (v > max) {
                    max = v;
                }
                if (v < min) {
                    min = v;
                }
            }
            SubjectStat stat = new SubjectStat();
            stat.setSubjectId(first.getSubjectId());
            stat.setSubjectCode(first.getSubjectCode());
            stat.setSubjectName(first.getSubjectName());
            stat.setCredit(first.getCredit());
            stat.setCount(count);
            stat.setAverage(round2(sum / count));
            stat.setPassCount(passCount);
            stat.setPassRate(round2(passCount * 100.0 / count));
            stat.setMaxScore(max);
            stat.setMinScore(min);
            stats.add(stat);
        }
        return stats;
    }

    /**
     * 统计有效成绩中的及格条数。
     */
    public int countPass(List<Score> scores) {
        int pass = 0;
        if (scores != null) {
            for (Score s : scores) {
                if (s != null && s.isNormal() && s.getScore().doubleValue() >= Score.PASS_LINE) {
                    pass++;
                }
            }
        }
        return pass;
    }

    /**
     * 学生排名：按学分加权平均分降序，同分按学号升序。
     * 加权平均分 = Σ(成绩 × 学分) / Σ学分（仅有效成绩）。
     *
     * @param scores 成绩明细
     * @return 带名次的排名列表
     */
    public List<StudentRank> buildRanking(List<Score> scores) {
        Map<Long, List<Score>> byStudent = new LinkedHashMap<Long, List<Score>>();
        if (scores != null) {
            for (Score s : scores) {
                if (s == null || !s.isNormal()) {
                    continue;
                }
                List<Score> bucket = byStudent.get(Long.valueOf(s.getStudentId()));
                if (bucket == null) {
                    bucket = new ArrayList<Score>();
                    byStudent.put(Long.valueOf(s.getStudentId()), bucket);
                }
                bucket.add(s);
            }
        }
        List<StudentRank> ranks = new ArrayList<StudentRank>();
        for (Map.Entry<Long, List<Score>> entry : byStudent.entrySet()) {
            List<Score> bucket = entry.getValue();
            Score first = bucket.get(0);
            int count = bucket.size();
            int passCount = 0;
            double weightedSum = 0.0;
            double creditSum = 0.0;
            for (Score s : bucket) {
                double v = s.getScore().doubleValue();
                double credit = s.getCredit() == null ? 0.0 : s.getCredit().doubleValue();
                weightedSum += v * credit;
                creditSum += credit;
                if (v >= Score.PASS_LINE) {
                    passCount++;
                }
            }
            StudentRank rank = new StudentRank();
            rank.setStudentId(first.getStudentId());
            rank.setStudentNo(first.getStudentNo());
            rank.setStudentName(first.getStudentName());
            rank.setClassName(first.getClassName());
            rank.setCount(count);
            rank.setPassCount(passCount);
            rank.setFailCount(count - passCount);
            rank.setWeightedAverage(creditSum == 0.0 ? 0.0 : round2(weightedSum / creditSum));
            rank.setPassRate(round2(passCount * 100.0 / count));
            ranks.add(rank);
        }
        ranks.sort(new Comparator<StudentRank>() {
            @Override
            public int compare(StudentRank a, StudentRank b) {
                int cmp = Double.compare(b.getWeightedAverage(), a.getWeightedAverage());
                if (cmp != 0) {
                    return cmp;
                }
                return a.getStudentNo().compareTo(b.getStudentNo());
            }
        });
        for (int i = 0; i < ranks.size(); i++) {
            ranks.get(i).setRank(i + 1);
        }
        return ranks;
    }

    /**
     * 学生个人汇总（纯函数，便于单元测试）。
     *
     * @param user   学生用户
     * @param scores 该生成绩明细（只统计有效记录）
     * @return 个人汇总
     */
    public StudentSummary summarizeStudent(User user, List<Score> scores) {
        StudentSummary summary = new StudentSummary();
        summary.setStudentId(user.getId());
        summary.setStudentNo(user.getUsername());
        summary.setStudentName(user.getRealName());
        summary.setClassName(user.getClassName());

        int count = 0;
        int passCount = 0;
        double sum = 0.0;
        double weightedSum = 0.0;
        double creditSum = 0.0;
        BigDecimal earnedCredits = BigDecimal.ZERO;
        if (scores != null) {
            for (Score s : scores) {
                if (s == null || !s.isNormal()) {
                    continue;
                }
                double v = s.getScore().doubleValue();
                double credit = s.getCredit() == null ? 0.0 : s.getCredit().doubleValue();
                count++;
                sum += v;
                weightedSum += v * credit;
                creditSum += credit;
                if (v >= Score.PASS_LINE) {
                    passCount++;
                    if (s.getCredit() != null) {
                        earnedCredits = earnedCredits.add(s.getCredit());
                    }
                }
            }
        }
        summary.setTotalCount(count);
        summary.setPassCount(passCount);
        summary.setFailCount(count - passCount);
        summary.setAverage(count == 0 ? 0.0 : round2(sum / count));
        summary.setWeightedAverage(creditSum == 0.0 ? 0.0 : round2(weightedSum / creditSum));
        summary.setPassRate(count == 0 ? 0.0 : round2(passCount * 100.0 / count));
        summary.setEarnedCredits(earnedCredits);
        return summary;
    }

    /**
     * 把成绩列表导出为 CSV 文本（含 BOM，表头中文）。
     */
    public String exportCsv(List<Score> scores) {
        List<String> headers = Arrays.asList("序号", "学号", "姓名", "班级", "科目代码", "科目名称",
                "学分", "成绩", "考试日期", "状态");
        List<List<String>> rows = new ArrayList<List<String>>();
        int seq = 1;
        if (scores != null) {
            for (Score s : scores) {
                rows.add(Arrays.asList(
                        String.valueOf(seq++),
                        s.getStudentNo(),
                        s.getStudentName(),
                        s.getClassName(),
                        s.getSubjectCode(),
                        s.getSubjectName(),
                        s.getCreditText(),
                        s.getScoreText(),
                        s.getExamDateText(),
                        s.getStatusText()));
            }
        }
        return CsvUtil.build(headers, rows);
    }

    // ==================================================================
    // 四、参数解析与校验（static，供单元测试与 Servlet 复用）
    // ==================================================================

    /**
     * 解析正整数 id。
     */
    public static long parseId(String text, String label) {
        String v = TextUtil.trim(text);
        if (v.isEmpty()) {
            throw new BusinessException(label + "不能为空。");
        }
        try {
            long id = Long.parseLong(v);
            if (id <= 0) {
                throw new BusinessException(label + "编号不合法：" + v);
            }
            return id;
        } catch (NumberFormatException e) {
            throw new BusinessException(label + "编号不合法：" + v);
        }
    }

    /**
     * 解析分数：必须是 0 ~ 100 的数字，最多两位小数。
     */
    public static BigDecimal parseScore(String text) {
        String v = TextUtil.trim(text);
        if (v.isEmpty()) {
            throw new BusinessException("分数不能为空。");
        }
        if (!v.matches("-?\\d{1,4}(\\.\\d{1,2})?")) {
            throw new BusinessException("分数格式不正确：应为 0 ~ 100 的数字，最多两位小数（当前输入：" + v + "）。");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(v);
        } catch (NumberFormatException e) {
            throw new BusinessException("分数格式不正确：" + v);
        }
        if (value.compareTo(MIN_SCORE) < 0 || value.compareTo(MAX_SCORE) > 0) {
            throw new BusinessException("分数必须在 0 ~ 100 之间，当前为 " + v + "。");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    /**
     * 解析考试日期：yyyy-MM-dd，不得晚于今天、不得早于 2000-01-01。
     */
    public static LocalDate parseExamDate(String text) {
        String v = TextUtil.trim(text);
        if (v.isEmpty()) {
            throw new BusinessException("考试日期不能为空。");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(v, DATE_FMT);
        } catch (DateTimeParseException e) {
            throw new BusinessException("考试日期格式不正确：应为 yyyy-MM-dd（当前输入：" + v + "）。");
        }
        if (date.isAfter(LocalDate.now())) {
            throw new BusinessException("考试日期不能晚于今天（" + LocalDate.now() + "）。");
        }
        if (date.isBefore(EARLIEST_EXAM_DATE)) {
            throw new BusinessException("考试日期不能早于 2000-01-01。");
        }
        return date;
    }

    /**
     * 校验操作原因：必填，去空格后不超过 200 字符。
     */
    public static String checkReason(String text, String actionName) {
        String v = TextUtil.trim(text);
        if (v.isEmpty()) {
            throw new BusinessException(actionName + "原因不能为空，请填写原因以便审计留痕。");
        }
        if (v.length() > MAX_REASON_LENGTH) {
            throw new BusinessException(actionName + "原因不能超过 " + MAX_REASON_LENGTH + " 个字符（当前 "
                    + v.length() + " 个）。");
        }
        return v;
    }

    private static String normalizeStatus(String status) {
        String v = TextUtil.trim(status);
        if (Score.STATUS_NORMAL.equals(v) || Score.STATUS_VOID.equals(v)) {
            return v;
        }
        return null;
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    // ==================================================================
    // 五、连接与事务模板
    // ==================================================================

    private interface ConnectionWork<T> {
        T run(Connection conn) throws SQLException;
    }

    private <T> T withConnection(ConnectionWork<T> work) throws SQLException {
        try (Connection conn = connectionProvider.getConnection()) {
            return work.run(conn);
        }
    }

    private <T> T inTransaction(ConnectionWork<T> work) throws SQLException {
        try (Connection conn = connectionProvider.getConnection()) {
            conn.setAutoCommit(false);
            try {
                T result = work.run(conn);
                conn.commit();
                return result;
            } catch (SQLException e) {
                rollbackQuietly(conn);
                throw e;
            } catch (RuntimeException e) {
                rollbackQuietly(conn);
                throw e;
            }
        }
    }

    private void rollbackQuietly(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException ignore) {
            // 回滚失败不覆盖原始异常
        }
    }

    /**
     * 轻量分页结果（Service 层返回，Servlet 直接放入 request）。
     *
     * @param <T> 行类型
     */
    public static class PageSlice<T> {
        private final List<T> items;
        private final int pageNo;
        private final int pageSize;
        private final int total;
        private final int totalPages;

        public PageSlice(List<T> items, int pageNo, int pageSize, int total, int totalPages) {
            this.items = items;
            this.pageNo = pageNo;
            this.pageSize = pageSize;
            this.total = total;
            this.totalPages = totalPages;
        }

        public List<T> getItems() {
            return items;
        }

        public int getPageNo() {
            return pageNo;
        }

        public int getPageSize() {
            return pageSize;
        }

        public int getTotal() {
            return total;
        }

        public int getTotalPages() {
            return totalPages;
        }

        public boolean isHasPrev() {
            return pageNo > 1;
        }

        public boolean isHasNext() {
            return pageNo < totalPages;
        }
    }
}