package com.score.service;

import com.score.dao.ScoreAuditDao;
import com.score.dao.ScoreDao;
import com.score.dao.SubjectDao;
import com.score.dao.UserDao;
import com.score.entity.Score;
import com.score.entity.ScoreAudit;
import com.score.entity.Subject;
import com.score.entity.User;
import com.score.util.PasswordUtil;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Service 层单元测试替身：用内存表 + 可回滚连接代理替代真实 MySQL。
 * 事务测试中，连接调用 setAutoCommit(false) 时保存快照，rollback 时恢复快照，
 * 从而验证“成绩变更 + 审计写入”的原子性，而不依赖外部数据库。
 */
final class ServiceTestFixture {

    /** 统一使用 123456 的 PBKDF2 摘要，避免每个用例重复做 12 万次迭代 */
    static final String PASSWORD_HASH = PasswordUtil.hash("123456");

    final Map<Long, User> users = new LinkedHashMap<Long, User>();
    final Map<Long, Subject> subjects = new LinkedHashMap<Long, Subject>();
    final Map<Long, Score> scores = new LinkedHashMap<Long, Score>();
    final List<ScoreAudit> audits = new ArrayList<ScoreAudit>();

    long nextScoreId = 100L;

    int connectionsOpened;
    int connectionsClosed;
    int commits;
    int rollbacks;
    final List<Boolean> autoCommitCalls = new ArrayList<Boolean>();

    private Map<Long, Score> snapshotScores;
    private List<ScoreAudit> snapshotAudits;
    private long snapshotNextScoreId;
    private boolean inTransaction;

    void seedStandardData() {
        addUser(1, "teacher1", "张伟", User.ROLE_TEACHER, null, User.STATUS_ACTIVE);
        addUser(2, "teacher2", "李娜", User.ROLE_TEACHER, null, User.STATUS_ACTIVE);
        addUser(3, "20230001", "李小明", User.ROLE_STUDENT, "24软工一班", User.STATUS_ACTIVE);
        addUser(4, "20230002", "王小华", User.ROLE_STUDENT, "24软工一班", User.STATUS_ACTIVE);
        addUser(5, "20230003", "赵小雨", User.ROLE_STUDENT, "24软工一班", User.STATUS_ACTIVE);
        addUser(6, "20230004", "陈小满", User.ROLE_STUDENT, "24软工一班", User.STATUS_ACTIVE);

        addSubject(1, "CS101", "Java程序设计", "4.0", 1);
        addSubject(2, "CS102", "数据库原理", "3.5", 1);
        addSubject(3, "CS201", "数据结构", "4.0", 2);
        addSubject(4, "MA101", "高等数学", "4.0", 2);

        addScore(1, 3, 1, "92", LocalDate.of(2026, 11, 10), Score.STATUS_NORMAL);
        addScore(2, 3, 2, "85.5", LocalDate.of(2026, 11, 10), Score.STATUS_NORMAL);
        addScore(3, 4, 1, "64", LocalDate.of(2026, 11, 10), Score.STATUS_NORMAL);
        addScore(4, 4, 2, "58", LocalDate.of(2026, 11, 10), Score.STATUS_NORMAL);
        addScore(5, 5, 1, "88", LocalDate.of(2026, 11, 10), Score.STATUS_NORMAL);
        addScore(6, 5, 2, "95", LocalDate.of(2026, 11, 10), Score.STATUS_NORMAL);
        addScore(7, 6, 1, "76", LocalDate.of(2026, 11, 10), Score.STATUS_NORMAL);
        addScore(8, 6, 2, "69", LocalDate.of(2026, 11, 10), Score.STATUS_NORMAL);
        addScore(9, 3, 3, "80", LocalDate.of(2026, 11, 10), Score.STATUS_NORMAL);
    }

    User addUser(long id, String username, String realName, String role, String className, String status) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setPassword(PASSWORD_HASH);
        u.setRealName(realName);
        u.setRole(role);
        u.setClassName(className);
        u.setStatus(status);
        u.setLoginFailCount(0);
        users.put(id, u);
        return u;
    }

    Subject addSubject(long id, String code, String name, String credit, long teacherId) {
        Subject s = new Subject();
        s.setId(id);
        s.setCode(code);
        s.setName(name);
        s.setCredit(new BigDecimal(credit));
        s.setTerm("2026-2027-1");
        s.setTeacherId(teacherId);
        User teacher = users.get(teacherId);
        s.setTeacherName(teacher == null ? null : teacher.getRealName());
        subjects.put(id, s);
        return s;
    }

    Score addScore(long id, long studentId, long subjectId, String value, LocalDate examDate, String status) {
        Score s = new Score();
        s.setId(id);
        s.setStudentId(studentId);
        s.setSubjectId(subjectId);
        s.setScore(new BigDecimal(value).setScale(2));
        s.setExamDate(examDate);
        s.setStatus(status);
        s.setCreatedBy(1L);
        scores.put(id, s);
        return s;
    }

    ScoreAudit addAudit(long scoreId, String action, String reason, long operatorId) {
        ScoreAudit a = new ScoreAudit();
        a.setId(audits.size() + 1L);
        a.setScoreId(scoreId);
        a.setAction(action);
        a.setReason(reason);
        a.setOperatorId(operatorId);
        a.setOperatorName(users.containsKey(operatorId) ? users.get(operatorId).getRealName() : null);
        a.setCreatedAt(LocalDateTime.now());
        audits.add(a);
        return a;
    }

    Connection openConnection() {
        connectionsOpened++;
        InvocationHandler handler = new InvocationHandler() {
            private boolean autoCommit = true;
            private boolean closed;

            @Override
            public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                String name = method.getName();
                if ("setAutoCommit".equals(name)) {
                    autoCommit = (Boolean) args[0];
                    autoCommitCalls.add(autoCommit);
                    if (!autoCommit) {
                        beginSnapshot();
                    }
                    return null;
                }
                if ("getAutoCommit".equals(name)) {
                    return autoCommit;
                }
                if ("commit".equals(name)) {
                    commits++;
                    clearSnapshot();
                    return null;
                }
                if ("rollback".equals(name)) {
                    rollbacks++;
                    restoreSnapshot();
                    return null;
                }
                if ("close".equals(name)) {
                    if (!closed) {
                        closed = true;
                        connectionsClosed++;
                    }
                    return null;
                }
                if ("isClosed".equals(name)) {
                    return closed;
                }
                if ("toString".equals(name)) {
                    return "InMemoryConnection";
                }
                if ("hashCode".equals(name)) {
                    return System.identityHashCode(proxy);
                }
                if ("equals".equals(name)) {
                    return proxy == args[0];
                }
                return defaultValue(method.getReturnType());
            }
        };
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(), new Class<?>[]{Connection.class}, handler);
    }

    private void beginSnapshot() {
        snapshotScores = new LinkedHashMap<Long, Score>();
        for (Map.Entry<Long, Score> e : scores.entrySet()) {
            snapshotScores.put(e.getKey(), copyScore(e.getValue()));
        }
        snapshotAudits = new ArrayList<ScoreAudit>();
        for (ScoreAudit a : audits) {
            snapshotAudits.add(copyAudit(a));
        }
        snapshotNextScoreId = nextScoreId;
        inTransaction = true;
    }

    private void clearSnapshot() {
        snapshotScores = null;
        snapshotAudits = null;
        inTransaction = false;
    }

    private void restoreSnapshot() {
        if (snapshotScores != null) {
            scores.clear();
            scores.putAll(snapshotScores);
            audits.clear();
            audits.addAll(snapshotAudits);
            nextScoreId = snapshotNextScoreId;
        }
        clearSnapshot();
    }

    boolean isInTransaction() {
        return inTransaction;
    }

    Score findScore(long id) {
        return scores.get(id);
    }

    Score hydratedScore(Score source) {
        Score s = copyScore(source);
        User student = users.get(s.getStudentId());
        if (student != null) {
            s.setStudentNo(student.getUsername());
            s.setStudentName(student.getRealName());
            s.setClassName(student.getClassName());
        }
        Subject subject = subjects.get(s.getSubjectId());
        if (subject != null) {
            s.setSubjectCode(subject.getCode());
            s.setSubjectName(subject.getName());
            s.setCredit(subject.getCredit());
            s.setSubjectTeacherId(subject.getTeacherId());
        }
        return s;
    }

    static Score copyScore(Score source) {
        Score s = new Score();
        s.setId(source.getId());
        s.setStudentId(source.getStudentId());
        s.setStudentNo(source.getStudentNo());
        s.setStudentName(source.getStudentName());
        s.setClassName(source.getClassName());
        s.setSubjectId(source.getSubjectId());
        s.setSubjectCode(source.getSubjectCode());
        s.setSubjectName(source.getSubjectName());
        s.setCredit(source.getCredit());
        s.setSubjectTeacherId(source.getSubjectTeacherId());
        s.setScore(source.getScore());
        s.setExamDate(source.getExamDate());
        s.setStatus(source.getStatus());
        s.setCreatedBy(source.getCreatedBy());
        s.setCreatedAt(source.getCreatedAt());
        s.setUpdatedAt(source.getUpdatedAt());
        return s;
    }

    static Subject copySubject(Subject source) {
        Subject s = new Subject();
        s.setId(source.getId());
        s.setCode(source.getCode());
        s.setName(source.getName());
        s.setCredit(source.getCredit());
        s.setTerm(source.getTerm());
        s.setTeacherId(source.getTeacherId());
        s.setTeacherName(source.getTeacherName());
        return s;
    }

    static User copyUser(User source) {
        User u = new User();
        u.setId(source.getId());
        u.setUsername(source.getUsername());
        u.setPassword(source.getPassword());
        u.setRealName(source.getRealName());
        u.setRole(source.getRole());
        u.setClassName(source.getClassName());
        u.setStatus(source.getStatus());
        u.setLoginFailCount(source.getLoginFailCount());
        u.setLockUntil(source.getLockUntil());
        u.setCreatedAt(source.getCreatedAt());
        return u;
    }

    static ScoreAudit copyAudit(ScoreAudit source) {
        ScoreAudit a = new ScoreAudit();
        a.setId(source.getId());
        a.setScoreId(source.getScoreId());
        a.setAction(source.getAction());
        a.setOldScore(source.getOldScore());
        a.setNewScore(source.getNewScore());
        a.setOldExamDate(source.getOldExamDate());
        a.setNewExamDate(source.getNewExamDate());
        a.setOldStatus(source.getOldStatus());
        a.setNewStatus(source.getNewStatus());
        a.setReason(source.getReason());
        a.setOperatorId(source.getOperatorId());
        a.setOperatorName(source.getOperatorName());
        a.setCreatedAt(source.getCreatedAt());
        a.setStudentNo(source.getStudentNo());
        a.setStudentName(source.getStudentName());
        a.setSubjectName(source.getSubjectName());
        return a;
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return Boolean.FALSE;
        }
        if (type == char.class) {
            return Character.valueOf('\0');
        }
        if (type == byte.class) {
            return Byte.valueOf((byte) 0);
        }
        if (type == short.class) {
            return Short.valueOf((short) 0);
        }
        if (type == int.class) {
            return Integer.valueOf(0);
        }
        if (type == long.class) {
            return Long.valueOf(0L);
        }
        if (type == float.class) {
            return Float.valueOf(0F);
        }
        return Double.valueOf(0D);
    }

    /** 成绩表 DAO 内存替身：查询结果补全学生/科目展示字段，写入作用于内存表 */
    static class FakeScoreDao extends ScoreDao {
        private final ServiceTestFixture db;
        boolean failNextUpdate;

        FakeScoreDao(ServiceTestFixture db) {
            this.db = db;
        }

        @Override
        public List<Score> findByTeacher(Connection conn, long teacherId, Long subjectId,
                                         String keyword, String status) {
            List<Score> result = new ArrayList<Score>();
            for (Score raw : db.scores.values()) {
                Score s = db.hydratedScore(raw);
                if (s.getSubjectTeacherId() != teacherId) {
                    continue;
                }
                if (subjectId != null && s.getSubjectId() != subjectId) {
                    continue;
                }
                if (status != null && !status.isEmpty() && !status.equals(s.getStatus())) {
                    continue;
                }
                if (keyword != null && !keyword.isEmpty()) {
                    String k = keyword.toLowerCase();
                    boolean matched = contains(s.getStudentNo(), k) || contains(s.getStudentName(), k)
                            || contains(s.getSubjectName(), k) || contains(s.getSubjectCode(), k);
                    if (!matched) {
                        continue;
                    }
                }
                result.add(s);
            }
            return result;
        }

        private boolean contains(String text, String keyword) {
            return text != null && text.toLowerCase().contains(keyword);
        }

        @Override
        public List<Score> findNormalByStudentId(Connection conn, long studentId) {
            List<Score> result = new ArrayList<Score>();
            for (Score raw : db.scores.values()) {
                if (raw.getStudentId() == studentId && raw.isNormal()) {
                    result.add(db.hydratedScore(raw));
                }
            }
            return result;
        }

        @Override
        public Score findById(Connection conn, long id) {
            Score raw = db.scores.get(id);
            return raw == null ? null : db.hydratedScore(raw);
        }

        @Override
        public Score findByStudentSubjectDate(Connection conn, long studentId, long subjectId, LocalDate examDate) {
            for (Score raw : db.scores.values()) {
                if (raw.getStudentId() == studentId && raw.getSubjectId() == subjectId
                        && raw.getExamDate().equals(examDate)) {
                    return db.hydratedScore(raw);
                }
            }
            return null;
        }

        @Override
        public long insert(Connection conn, Score score) {
            long id = db.nextScoreId++;
            Score saved = copyScore(score);
            saved.setId(id);
            saved.setStatus(Score.STATUS_NORMAL);
            db.scores.put(id, saved);
            return id;
        }

        @Override
        public int updateScore(Connection conn, long id, BigDecimal newScore, LocalDate newExamDate)
                throws SQLException {
            if (failNextUpdate) {
                failNextUpdate = false;
                throw new SQLException("模拟成绩表更新失败");
            }
            Score raw = db.scores.get(id);
            if (raw == null || !raw.isNormal()) {
                return 0;
            }
            raw.setScore(newScore);
            raw.setExamDate(newExamDate);
            return 1;
        }

        @Override
        public int updateStatus(Connection conn, long id, String expectedStatus, String newStatus) {
            Score raw = db.scores.get(id);
            if (raw == null || !expectedStatus.equals(raw.getStatus())) {
                return 0;
            }
            raw.setStatus(newStatus);
            return 1;
        }
    }

    static class FakeSubjectDao extends SubjectDao {
        private final ServiceTestFixture db;

        FakeSubjectDao(ServiceTestFixture db) {
            this.db = db;
        }

        @Override
        public List<Subject> findByTeacherId(Connection conn, long teacherId) {
            List<Subject> result = new ArrayList<Subject>();
            for (Subject s : db.subjects.values()) {
                if (s.getTeacherId() == teacherId) {
                    result.add(copySubject(s));
                }
            }
            return result;
        }

        @Override
        public Subject findById(Connection conn, long id) {
            Subject s = db.subjects.get(id);
            return s == null ? null : copySubject(s);
        }
    }

    static class FakeUserDao extends UserDao {
        private final ServiceTestFixture db;

        FakeUserDao(ServiceTestFixture db) {
            this.db = db;
        }

        @Override
        public User findByUsername(Connection conn, String username) {
            for (User u : db.users.values()) {
                if (u.getUsername().equals(username)) {
                    return copyUser(u);
                }
            }
            return null;
        }

        @Override
        public User findById(Connection conn, long id) {
            User u = db.users.get(id);
            return u == null ? null : copyUser(u);
        }

        @Override
        public List<User> findAllActiveStudents(Connection conn) {
            List<User> result = new ArrayList<User>();
            for (User u : db.users.values()) {
                if (u.isStudent() && u.isActive()) {
                    result.add(copyUser(u));
                }
            }
            return result;
        }

        @Override
        public int updateLoginFailure(Connection conn, long userId, int failCount, LocalDateTime lockUntil) {
            User stored = db.users.get(userId);
            if (stored == null) {
                return 0;
            }
            stored.setLoginFailCount(failCount);
            stored.setLockUntil(lockUntil);
            return 1;
        }

        @Override
        public int resetLoginFailure(Connection conn, long userId) {
            User stored = db.users.get(userId);
            if (stored == null) {
                return 0;
            }
            stored.setLoginFailCount(0);
            stored.setLockUntil(null);
            return 1;
        }
    }

    static class FakeScoreAuditDao extends ScoreAuditDao {
        private final ServiceTestFixture db;
        boolean failNextInsert;

        FakeScoreAuditDao(ServiceTestFixture db) {
            this.db = db;
        }

        @Override
        public void insert(Connection conn, ScoreAudit audit) throws SQLException {
            if (failNextInsert) {
                failNextInsert = false;
                throw new SQLException("模拟 score_audit 表不可写（异常回滚测试）");
            }
            ScoreAudit saved = copyAudit(audit);
            saved.setId(db.audits.size() + 1L);
            saved.setCreatedAt(LocalDateTime.now());
            db.audits.add(saved);
        }

        @Override
        public List<ScoreAudit> findByTeacher(Connection conn, long teacherId, int limit) {
            List<ScoreAudit> result = new ArrayList<ScoreAudit>();
            for (ScoreAudit raw : db.audits) {
                Score score = db.scores.get(raw.getScoreId());
                if (score == null) {
                    continue;
                }
                Subject subject = db.subjects.get(score.getSubjectId());
                if (subject == null || subject.getTeacherId() != teacherId) {
                    continue;
                }
                ScoreAudit a = copyAudit(raw);
                Score hydrated = db.hydratedScore(score);
                a.setStudentNo(hydrated.getStudentNo());
                a.setStudentName(hydrated.getStudentName());
                a.setSubjectName(hydrated.getSubjectName());
                result.add(a);
                if (result.size() >= limit) {
                    break;
                }
            }
            return result;
        }
    }
}