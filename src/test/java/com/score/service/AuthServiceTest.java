package com.score.service;

import com.score.entity.User;
import com.score.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 端点 POST /login 对应的 AuthService 单元测试：
 * 登录成功/失败、连续 5 次锁定 10 分钟、锁定期拒绝正确密码、停用与不存在账号。
 */
class AuthServiceTest {

    private ServiceTestFixture db;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        db = new ServiceTestFixture();
        db.seedStandardData();
        ServiceTestFixture.FakeUserDao userDao = new ServiceTestFixture.FakeUserDao(db);
        ConnectionProvider provider = new ConnectionProvider() {
            @Override
            public java.sql.Connection getConnection() {
                return db.openConnection();
            }
        };
        authService = new AuthService(userDao, provider);
    }

    @Test
    @DisplayName("登录成功：正确口令通过 PBKDF2 校验，返回用户并关闭连接")
    void loginSuccessReturnsUser() throws Exception {
        User user = authService.login("teacher1", "123456");

        assertEquals(1L, user.getId());
        assertEquals(User.ROLE_TEACHER, user.getRole());
        assertEquals("张伟", user.getRealName());
        assertEquals(0, db.users.get(1L).getLoginFailCount());
        assertEquals(1, db.connectionsOpened);
        assertEquals(1, db.connectionsClosed);
    }

    @Test
    @DisplayName("密码错误：提示统一文案并累计失败次数")
    void wrongPasswordIncrementsFailCount() throws Exception {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login("teacher1", "wrong-pass"));

        assertTrue(ex.getMessage().contains("账号或密码错误"));
        assertTrue(ex.getMessage().contains("当前已失败 1 次"));
        assertEquals(1, db.users.get(1L).getLoginFailCount());
        assertEquals(null, db.users.get(1L).getLockUntil());
    }

    @Test
    @DisplayName("连续 5 次失败：第 5 次锁定 10 分钟，数据库记录失败次数与 lock_until")
    void fifthFailureLocksAccountForTenMinutes() throws Exception {
        for (int i = 1; i <= 4; i++) {
            assertThrows(BusinessException.class, () -> authService.login("teacher1", "wrong-pass"));
        }
        BusinessException fifth = assertThrows(BusinessException.class,
                () -> authService.login("teacher1", "wrong-pass"));

        assertTrue(fifth.getMessage().contains("连续登录失败 5 次"));
        assertTrue(fifth.getMessage().contains("账号已锁定 10 分钟"));
        assertEquals(5, db.users.get(1L).getLoginFailCount());
        assertNotNull(db.users.get(1L).getLockUntil());
        assertTrue(db.users.get(1L).getLockUntil().isAfter(LocalDateTime.now()));
    }

    @Test
    @DisplayName("锁定期内：即使输入正确密码也不放行")
    void lockedAccountRejectsCorrectPassword() {
        User stored = db.users.get(1L);
        stored.setLoginFailCount(5);
        stored.setLockUntil(LocalDateTime.now().plusMinutes(5));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login("teacher1", "123456"));

        assertTrue(ex.getMessage().contains("账号已临时锁定"));
        assertEquals(5, db.users.get(1L).getLoginFailCount());
        assertNotNull(db.users.get(1L).getLockUntil());
    }

    @Test
    @DisplayName("不存在的账号：与密码错误使用相同提示，不暴露账号是否存在")
    void unknownAccountUsesUnifiedMessage() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login("no_such_user", "123456"));
        assertTrue(ex.getMessage().contains("账号或密码错误"));
        assertTrue(db.users.containsKey(1L));
    }

    @Test
    @DisplayName("停用账号：正确密码也拒绝登录并提示联系任课教师")
    void disabledAccountRejected() {
        db.users.get(2L).setStatus(User.STATUS_DISABLED);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login("teacher2", "123456"));
        assertTrue(ex.getMessage().contains("该账号已停用"));
    }

    @Test
    @DisplayName("锁定期已过：失败次数从 1 重新计数")
    void expiredLockRestartsFailureCount() throws Exception {
        User stored = db.users.get(1L);
        stored.setLoginFailCount(5);
        stored.setLockUntil(LocalDateTime.now().minusMinutes(1));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.login("teacher1", "wrong-pass"));

        assertTrue(ex.getMessage().contains("当前已失败 1 次"));
        assertEquals(1, db.users.get(1L).getLoginFailCount());
    }
}