package com.score.service;

import com.score.entity.Score;
import com.score.entity.ScoreAudit;
import com.score.entity.StudentSummary;
import com.score.entity.Subject;
import com.score.entity.User;
import com.score.exception.BusinessException;
import com.score.exception.ForbiddenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 按《接口清单.md》的端点定义编写的 Service 层单元测试：
 * 覆盖 GET /teacher/score（list/edit/export）、POST /teacher/score（save/void/restore）、
 * GET /teacher/audit、GET /student/score 对应的业务行为；不依赖真实 MySQL。
 */
class ScoreServiceEndpointTest {

    private ServiceTestFixture db;
    private ServiceTestFixture.FakeScoreDao scoreDao;
    private ServiceTestFixture.FakeScoreAuditDao auditDao;
    private ScoreService service;

    @BeforeEach
    void setUp() {
        db = new ServiceTestFixture();
        db.seedStandardData();
        scoreDao = new ServiceTestFixture.FakeScoreDao(db);
        ServiceTestFixture.FakeSubjectDao subjectDao = new ServiceTestFixture.FakeSubjectDao(db);
        ServiceTestFixture.FakeUserDao userDao = new ServiceTestFixture.FakeUserDao(db);
        auditDao = new ServiceTestFixture.FakeScoreAuditDao(db);
        ConnectionProvider provider = new ConnectionProvider() {
            @Override
            public java.sql.Connection getConnection() {
                return db.openConnection();
            }
        };
        service = new ScoreService(scoreDao, subjectDao, userDao, auditDao, provider);
    }

    private User teacher(long id) {
        return ServiceTestFixture.copyUser(db.users.get(id));
    }

    private String yesterday() {
        return LocalDate.now().minusDays(1).toString();
    }

    // ---------- 端点 5：GET /teacher/score ----------

    @Test
    @DisplayName("端点 GET /teacher/score?action=list：Teacher 只看到本人任教范围的成绩，并支持科目/关键字/状态筛选")
    void endpointTeacherListFiltersWithinTeacherScope() throws Exception {
        db.addScore(20, 3, 1, "99", LocalDate.of(2026, 11, 11), Score.STATUS_VOID);

        List<Score> all = service.listScores(1L, null, null, null);
        assertEquals(9, all.size());
        for (Score s : all) {
            assertEquals(1L, s.getSubjectTeacherId(), "teacher1 不应看到其他教师任教科目的成绩");
        }
        assertFalse(all.stream().anyMatch(s -> s.getId() == 9L), "teacher2 的成绩不应出现在 teacher1 列表");

        assertEquals(5, service.listScores(1L, 1L, null, null).size());   // Java程序设计：4 条有效 + 1 条作废
        assertEquals(1, service.listScores(1L, 1L, "李小明", Score.STATUS_NORMAL).size());
        assertEquals(2, service.listScores(1L, 1L, "李小明", null).size()); // 有效 + 作废各 1 条
        assertEquals(2, service.listScores(1L, null, "李小明", Score.STATUS_NORMAL).size()); // Java程序设计 + 数据库原理
        assertEquals(4, service.listScores(1L, null, "数据库", null).size());
        assertEquals(1, service.listScores(1L, null, null, Score.STATUS_VOID).size());
    }

    @Test
    @DisplayName("端点 GET /teacher/score?action=list：指定非本人任教科目返回 403（ForbiddenException）")
    void endpointTeacherListRejectsForeignSubject() {
        ForbiddenException ex = assertThrows(ForbiddenException.class,
                () -> service.listScores(1L, 3L, null, null));
        assertTrue(ex.getMessage().contains("只能查看本人任教科目"));
    }

    @Test
    @DisplayName("端点 GET /teacher/score?action=edit：本人成绩可回填，他任教返回 403，不存在给中文提示")
    void endpointTeacherEditUsesOwnedScore() throws Exception {
        Score own = service.getOwnedScore(1L, 1L);
        assertEquals("李小明", own.getStudentName());
        assertEquals("92.00", own.getScoreText());

        assertThrows(ForbiddenException.class, () -> service.getOwnedScore(9L, 1L));
        BusinessException missing = assertThrows(BusinessException.class, () -> service.getOwnedScore(999L, 1L));
        assertTrue(missing.getMessage().contains("成绩记录不存在"));
    }

    @Test
    @DisplayName("端点 GET /teacher/score?action=export：按当前数据范围导出 CSV（BOM + 中文表头 + 两位小数）")
    void endpointTeacherExportBuildsCsvFromScopedList() throws Exception {
        List<Score> rows = service.listScores(1L, 1L, null, null);
        String csv = service.exportCsv(rows);
        assertNotNull(csv);
        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("序号,学号,姓名,班级,科目代码,科目名称,学分,成绩,考试日期,状态"));
        assertTrue(csv.contains("李小明"));
        assertTrue(csv.contains("92.00"));
        assertFalse(csv.contains("数据库原理"), "导出只包含筛选后的 Java程序设计 成绩");
        assertFalse(csv.contains("赵小雨,24软工一班,CS102"));
    }

    // ---------- 端点 6：POST /teacher/score（save / void / restore） ----------

    @Test
    @DisplayName("端点 POST /teacher/score action=save（新增）：同一事务写入成绩与 CREATE 审计")
    void endpointSaveCreatesScoreAndAudit() throws Exception {
        String examDate = yesterday();
        long newId = service.createScore(teacher(1), "6", "1", "77.5", examDate);

        Score saved = db.findScore(newId);
        assertNotNull(saved);
        assertEquals(6L, saved.getStudentId());
        assertEquals("77.50", saved.getScore().toPlainString());
        assertEquals(Score.STATUS_NORMAL, saved.getStatus());

        assertEquals(1, db.audits.size());
        ScoreAudit audit = db.audits.get(0);
        assertEquals(newId, audit.getScoreId());
        assertEquals(ScoreAudit.ACTION_CREATE, audit.getAction());
        assertEquals("77.50", audit.getNewScore().toPlainString());
        assertEquals(examDate, audit.getNewExamDate().toString());
        assertEquals("新增录入", audit.getReason());
        assertEquals("张伟", audit.getOperatorName());
        assertEquals(1, db.commits);
        assertEquals(0, db.rollbacks);
        assertTrue(db.autoCommitCalls.contains(Boolean.FALSE));
    }

    @Test
    @DisplayName("端点 POST /teacher/score action=save（新增）：重复记录、学生不存在、非任教科目均被拒绝且不落库")
    void endpointSaveValidatesDuplicateStudentAndSubject() throws Exception {
        BusinessException dup = assertThrows(BusinessException.class,
                () -> service.createScore(teacher(1), "3", "1", "70", "2026-11-10"));
        assertTrue(dup.getMessage().contains("已有成绩记录"));

        BusinessException missing = assertThrows(BusinessException.class,
                () -> service.createScore(teacher(1), "999", "1", "70", yesterday()));
        assertTrue(missing.getMessage().contains("所选学生不存在或已停用"));

        assertThrows(ForbiddenException.class,
                () -> service.createScore(teacher(1), "6", "3", "70", yesterday()));

        assertEquals(9, db.scores.size(), "全部失败后成绩表不应新增记录");
        assertEquals(0, db.audits.size(), "全部失败后审计表不应新增记录");
    }

    @Test
    @DisplayName("端点 POST /teacher/score action=save（修改）：原因必填，成功时审计记录旧值/新值")
    void endpointSaveUpdatesScoreWithReasonAndAudit() throws Exception {
        service.updateScore(teacher(1), "1", "95", "2026-11-10", "复核更正");

        assertEquals("95.00", db.findScore(1L).getScore().toPlainString());
        assertEquals(1, db.audits.size());
        ScoreAudit audit = db.audits.get(0);
        assertEquals(ScoreAudit.ACTION_UPDATE, audit.getAction());
        assertEquals("92.00", audit.getOldScore().toPlainString());
        assertEquals("95.00", audit.getNewScore().toPlainString());
        assertEquals("复核更正", audit.getReason());
        assertEquals("张伟", audit.getOperatorName());

        BusinessException noReason = assertThrows(BusinessException.class,
                () -> service.updateScore(teacher(1), "1", "96", "2026-11-10", "   "));
        assertTrue(noReason.getMessage().contains("修改原因不能为空"));
        assertEquals("95.00", db.findScore(1L).getScore().toPlainString());
        assertEquals(1, db.audits.size());
    }

    @Test
    @DisplayName("端点 POST /teacher/score action=void/restore：状态机 NORMAL ↔ VOID 与审计完整")
    void endpointVoidAndRestoreFollowStateMachine() throws Exception {
        service.voidScore(teacher(1), "1", "考试作弊");
        assertEquals(Score.STATUS_VOID, db.findScore(1L).getStatus());
        assertEquals(ScoreAudit.ACTION_VOID, db.audits.get(0).getAction());
        assertEquals(Score.STATUS_NORMAL, db.audits.get(0).getOldStatus());
        assertEquals(Score.STATUS_VOID, db.audits.get(0).getNewStatus());

        BusinessException repeatVoid = assertThrows(BusinessException.class,
                () -> service.voidScore(teacher(1), "1", "重复作废"));
        assertTrue(repeatVoid.getMessage().contains("已是作废状态"));

        BusinessException updateVoid = assertThrows(BusinessException.class,
                () -> service.updateScore(teacher(1), "1", "96", "2026-11-10", "尝试修改作废记录"));
        assertTrue(updateVoid.getMessage().contains("已作废的成绩不能修改"));

        service.restoreScore(teacher(1), "1", "复核后恢复");
        assertEquals(Score.STATUS_NORMAL, db.findScore(1L).getStatus());
        assertEquals(2, db.audits.size());
        ScoreAudit restoreAudit = db.audits.get(1);
        assertEquals(ScoreAudit.ACTION_RESTORE, restoreAudit.getAction());
        assertEquals(Score.STATUS_VOID, restoreAudit.getOldStatus());
        assertEquals(Score.STATUS_NORMAL, restoreAudit.getNewStatus());

        BusinessException repeatRestore = assertThrows(BusinessException.class,
                () -> service.restoreScore(teacher(1), "1", "重复恢复"));
        assertTrue(repeatRestore.getMessage().contains("当前为有效状态"));
    }

    // ---------- 端点 7：GET /teacher/audit ----------

    @Test
    @DisplayName("端点 GET /teacher/audit：按教师任教范围隔离审计记录，最多返回 200 条")
    void endpointAuditListIsScopedAndLimited() throws Exception {
        service.updateScore(teacher(1), "1", "93", "2026-11-10", "teacher1 修改");
        service.createScore(teacher(2), "3", "3", "88", yesterday());

        List<ScoreAudit> teacher1Audits = service.listAuditRecords(1L);
        assertEquals(1, teacher1Audits.size());
        assertEquals("teacher1 修改", teacher1Audits.get(0).getReason());
        assertEquals("张伟", teacher1Audits.get(0).getOperatorName());

        List<ScoreAudit> teacher2Audits = service.listAuditRecords(2L);
        assertEquals(1, teacher2Audits.size());
        assertEquals("李娜", teacher2Audits.get(0).getOperatorName());

        for (int i = 0; i < 205; i++) {
            db.addAudit(1L, ScoreAudit.ACTION_UPDATE, "批量审计 " + i, 1L);
        }
        assertEquals(200, service.listAuditRecords(1L).size(), "审计查询上限应为 200 条");
    }

    // ---------- 端点 8：GET /student/score ----------

    @Test
    @DisplayName("端点 GET /student/score：只返回本人有效成绩与正确汇总，作废记录不参与统计")
    void endpointStudentScoreOnlyReturnsOwnNormalScores() throws Exception {
        db.addScore(20, 3, 1, "99", LocalDate.of(2026, 11, 11), Score.STATUS_VOID);

        StudentSummary summary = service.getStudentSummary(3L);
        assertEquals(3, summary.getTotalCount());
        assertEquals(3, summary.getPassCount());
        assertEquals(0, summary.getFailCount());
        assertEquals(85.83, summary.getAverage(), 0.0001);
        assertEquals(85.85, summary.getWeightedAverage(), 0.0001);
        assertEquals(100.00, summary.getPassRate(), 0.0001);
        assertEquals("11.5", summary.getEarnedCreditsText());

        List<Score> scores = service.listStudentScores(3L);
        assertEquals(3, scores.size());
        for (Score s : scores) {
            assertEquals(3L, s.getStudentId());
            assertTrue(s.isNormal());
            assertFalse("99.00".equals(s.getScoreText()), "作废的 99 分不应返回给学生");
        }
        assertFalse(scores.stream().anyMatch(s -> s.getStudentId() != 3L), "学生端不能看到他人成绩");
    }

    @Test
    @DisplayName("端点 GET /student/score：Session 用户不存在或不是学生时抛出业务异常，不返回任何成绩")
    void endpointStudentScoreRejectsNonStudentOrMissingUser() {
        BusinessException teacherAsStudent = assertThrows(BusinessException.class,
                () -> service.getStudentSummary(1L));
        assertTrue(teacherAsStudent.getMessage().contains("学生信息不存在"));

        BusinessException missing = assertThrows(BusinessException.class,
                () -> service.getStudentSummary(999L));
        assertTrue(missing.getMessage().contains("学生信息不存在"));
    }

    // ---------- 端点 5 的辅助数据：科目与启用学生下拉 ----------

    @Test
    @DisplayName("端点 GET /teacher/score 辅助数据：只返回本人任教科目与启用状态学生")
    void endpointTeacherLookupOnlyReturnsOwnedSubjectsAndActiveStudents() throws Exception {
        db.addUser(7, "20230005", "停用同学", User.ROLE_STUDENT, "24软工一班", User.STATUS_DISABLED);

        List<Subject> subjects = service.listSubjects(1L);
        assertEquals(2, subjects.size());
        assertEquals("CS101", subjects.get(0).getCode());
        assertEquals("CS102", subjects.get(1).getCode());

        List<User> students = service.listStudents();
        assertEquals(4, students.size());
        assertFalse(students.stream().anyMatch(u -> u.getId() == 7L), "停用学生不应出现在下拉框");
        assertTrue(students.stream().allMatch(User::isActive));
    }
}