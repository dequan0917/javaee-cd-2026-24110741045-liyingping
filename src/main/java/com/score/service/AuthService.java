package com.score.service;

import com.score.dao.UserDao;
import com.score.entity.User;
import com.score.exception.BusinessException;
import com.score.util.DBUtil;
import com.score.util.PasswordUtil;
import com.score.util.TextUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 认证业务：登录校验、失败计数与临时锁定。
 * <p>
 * 业务规则（BR-01 / BR-02）：
 * <ol>
 *   <li>账号不存在、密码错误统一提示“账号或密码错误”，不暴露账号是否存在；</li>
 *   <li>连续失败 5 次锁定 10 分钟；锁定期间即使输入正确密码也不放行；</li>
 *   <li>登录成功清零失败计数；停用账号禁止登录。</li>
 * </ol>
 * </p>
 */
public class AuthService {

    /** 连续失败多少次后锁定 */
    public static final int MAX_FAIL_COUNT = 5;

    /** 锁定时长（分钟） */
    public static final int LOCK_MINUTES = 10;

    private final UserDao userDao;
    private final ConnectionProvider connectionProvider;

    /**
     * 生产构造：使用真实 UserDao 与 DBUtil 连接。
     */
    public AuthService() {
        this(new UserDao(), new ConnectionProvider() {
            @Override
            public Connection getConnection() throws SQLException {
                return DBUtil.getConnection();
            }
        });
    }

    /**
     * 供单元测试注入替身。
     */
    AuthService(UserDao userDao, ConnectionProvider connectionProvider) {
        this.userDao = userDao;
        this.connectionProvider = connectionProvider;
    }

    /**
     * 执行登录。
     *
     * @param username 账号（调用方已去空格）
     * @param password 明文密码（调用方已去空格）
     * @return 登录成功的用户
     * @throws BusinessException 校验失败（提示文字面向用户）
     * @throws SQLException      数据库访问异常
     */
    public User login(String username, String password) throws SQLException {
        try (Connection conn = connectionProvider.getConnection()) {
            User user = userDao.findByUsername(conn, username);
            if (user == null) {
                throw new BusinessException("账号或密码错误，请重新输入。");
            }
            if (!user.isActive()) {
                throw new BusinessException("该账号已停用，请联系任课教师处理。");
            }

            LocalDateTime now = LocalDateTime.now();
            if (user.getLockUntil() != null && user.getLockUntil().isAfter(now)) {
                long minutes = Math.max(1, Duration.between(now, user.getLockUntil()).toMinutes() + 1);
                throw new BusinessException("登录失败次数过多，账号已临时锁定，请 " + minutes + " 分钟后再试。");
            }

            if (!PasswordUtil.matches(password, user.getPassword())) {
                // 锁定期已过则从 1 重新计数；否则在原计数上累加
                boolean lockExpired = user.getLockUntil() != null && !user.getLockUntil().isAfter(now);
                int fails = lockExpired ? 1 : user.getLoginFailCount() + 1;
                if (fails >= MAX_FAIL_COUNT) {
                    userDao.updateLoginFailure(conn, user.getId(), fails, now.plusMinutes(LOCK_MINUTES));
                    throw new BusinessException("连续登录失败 " + MAX_FAIL_COUNT + " 次，账号已锁定 "
                            + LOCK_MINUTES + " 分钟，请稍后再试。");
                }
                userDao.updateLoginFailure(conn, user.getId(), fails, null);
                throw new BusinessException("账号或密码错误，请重新输入。（连续失败 " + MAX_FAIL_COUNT
                        + " 次将锁定 " + LOCK_MINUTES + " 分钟，当前已失败 " + fails + " 次）");
            }

            if (user.getLoginFailCount() > 0 || user.getLockUntil() != null) {
                userDao.resetLoginFailure(conn, user.getId());
                user.setLoginFailCount(0);
                user.setLockUntil(null);
            }
            return user;
        }
    }

    /**
     * 供 Servlet 复用的非空校验。
     *
     * @param username 账号
     * @param password 密码
     * @return 校验通过返回 null，否则返回错误提示
     */
    public String checkLoginInput(String username, String password) {
        if (TextUtil.isBlank(username) || TextUtil.isBlank(password)) {
            return "账号和密码不能为空，请重新输入。";
        }
        return null;
    }
}