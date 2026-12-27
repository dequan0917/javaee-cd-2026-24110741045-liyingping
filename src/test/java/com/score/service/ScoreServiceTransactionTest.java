package com.score.service;

import com.score.entity.Score;
import com.score.entity.User;
import com.score.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据库访问层事务回滚单元测试：
 * 用可回滚的内存连接替身验证 ScoreService.inTransaction 的原子性——
 * 异常发生时 commit 不被调用、rollback 被调用，成绩变更与审计记录同时回退。
 */
class ScoreServiceTransactionTest {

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

    @Test
    @DisplayName("事务提交：修改成绩成功时，成绩更新与 UPDATE 审计在同一事务中提交")
    void updateScoreCommitsScoreAndAuditTogether() throws Exception {
        service.updateScore(teacher(1), "1", "95", "2026-11-10", "复核更正");

        assertEquals(1, db.commits);
        assertEquals(0, db.rollbacks);
        assertEquals(1, db.connectionsOpened);
        assertEquals(1, db.connectionsClosed);
        assertTrue(db.autoCommitCalls.contains(Boolean.FALSE), "写操作必须在 autoCommit=false 的事务中执行");
        assertFalse(db.isInTransaction(), "commit 后事务应已结束");

        assertEquals("95.00", db.findScore(1L).getScore().toPlainString());
        assertEquals(1, db.audits.size());
        assertEquals("UPDATE", db.audits.get(0).getAction());
        assertEquals("92.00", db.audits.get(0).getOldScore().toPlainString());
        assertEquals("95.00", db.audits.get(0).getNewScore().toPlainString());
    }

    @Test
    @DisplayName("事务回滚：修改成绩时审计写入失败，成绩变更回滚（仍为 92.00），审计不落库")
    void updateScoreRollsBackWhenAuditInsertFails() {
        auditDao.failNextInsert = true;

        SQLException ex = assertThrows(SQLException.class,
                () -> service.updateScore(teacher(1), "1", "95", "2026-11-10", "复核更正"));
        assertTrue(ex.getMessage().contains("score_audit"));

        assertEquals(0, db.commits, "异常时不能提交事务");
        assertEquals(1, db.rollbacks, "异常时必须调用 rollback");
        assertEquals(1, db.connectionsOpened);
        assertEquals(1, db.connectionsClosed);
        assertFalse(db.isInTransaction());
        assertEquals("92.00", db.findScore(1L).getScore().toPlainString(), "成绩更新应随事务回滚到 92.00");
        assertTrue(db.audits.isEmpty(), "审计记录应随事务回滚，不能只留下成绩修改");
    }

    @Test
    @DisplayName("事务回滚：新增成绩时审计写入失败，新增成绩与自增占用一并回滚")
    void createScoreRollsBackWhenAuditInsertFails() {
        auditDao.failNextInsert = true;

        assertThrows(SQLException.class,
                () -> service.createScore(teacher(1), "6", "1", "77.5", yesterday()));

        assertEquals(0, db.commits);
        assertEquals(1, db.rollbacks);
        assertEquals(9, db.scores.size(), "新增的成绩记录必须被回滚");
        assertEquals(100L, db.nextScoreId, "自增主键占用也应回滚，避免无记录的空洞");
        assertTrue(db.audits.isEmpty(), "审计记录不应残留");
    }

    @Test
    @DisplayName("事务回滚：作废成绩时审计写入失败，状态保持 NORMAL")
    void voidScoreRollsBackWhenAuditInsertFails() {
        auditDao.failNextInsert = true;

        assertThrows(SQLException.class, () -> service.voidScore(teacher(1), "1", "考试作弊"));

        assertEquals(0, db.commits);
        assertEquals(1, db.rollbacks);
        assertEquals(Score.STATUS_NORMAL, db.findScore(1L).getStatus(), "状态变更应随事务回滚");
        assertTrue(db.audits.isEmpty());
    }

    @Test
    @DisplayName("事务回滚：成绩表更新本身抛出 SQLException 时，不写审计并回滚")
    void updateScoreRollsBackWhenScoreUpdateFails() {
        scoreDao.failNextUpdate = true;

        assertThrows(SQLException.class,
                () -> service.updateScore(teacher(1), "1", "95", "2026-11-10", "复核更正"));

        assertEquals(0, db.commits);
        assertEquals(1, db.rollbacks);
        assertEquals("92.00", db.findScore(1L).getScore().toPlainString());
        assertTrue(db.audits.isEmpty(), "成绩更新失败时不应继续写入审计");
    }

    @Test
    @DisplayName("事务回滚：业务校验失败（分数无变化）也走回滚路径，不提交也不写审计")
    void businessValidationFailureRollsBackWithoutCommit() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.updateScore(teacher(1), "1", "92", "2026-11-10", "无需保存"));
        assertTrue(ex.getMessage().contains("均未变化"));

        assertEquals(0, db.commits);
        assertEquals(1, db.rollbacks);
        assertEquals("92.00", db.findScore(1L).getScore().toPlainString());
        assertTrue(db.audits.isEmpty());
    }
}