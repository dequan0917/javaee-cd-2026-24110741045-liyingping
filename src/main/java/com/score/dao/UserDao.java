package com.score.dao;

import com.score.entity.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 用户数据访问对象。所有 SQL 均使用 PreparedStatement 占位符。
 */
public class UserDao {

    private static final String COLUMNS =
            "id, username, password, real_name, role, class_name, status, login_fail_count, lock_until, created_at";

    public User findByUsername(Connection conn, String username) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM `user` WHERE username = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public User findById(Connection conn, long id) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM `user` WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    /**
     * 查询全部处于启用状态的学生，按学号升序（教师端新增成绩的下拉框使用）。
     */
    public List<User> findAllActiveStudents(Connection conn) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM `user` WHERE role = ? AND status = ? ORDER BY username ASC";
        List<User> list = new ArrayList<User>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, User.ROLE_STUDENT);
            ps.setString(2, User.STATUS_ACTIVE);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    /**
     * 记录一次登录失败：更新连续失败次数与（可选的）锁定截止时间。
     *
     * @param conn      数据库连接
     * @param userId    用户主键
     * @param failCount 更新后的连续失败次数
     * @param lockUntil 锁定截止时间；不锁定传 null
     * @return 受影响行数
     * @throws SQLException 数据库访问异常
     */
    public int updateLoginFailure(Connection conn, long userId, int failCount, LocalDateTime lockUntil) throws SQLException {
        String sql = "UPDATE `user` SET login_fail_count = ?, lock_until = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, failCount);
            if (lockUntil == null) {
                ps.setTimestamp(2, null);
            } else {
                ps.setTimestamp(2, Timestamp.valueOf(lockUntil));
            }
            ps.setLong(3, userId);
            return ps.executeUpdate();
        }
    }

    /**
     * 登录成功后清零失败计数与锁定时间。
     */
    public int resetLoginFailure(Connection conn, long userId) throws SQLException {
        String sql = "UPDATE `user` SET login_fail_count = 0, lock_until = NULL WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            return ps.executeUpdate();
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setPassword(rs.getString("password"));
        user.setRealName(rs.getString("real_name"));
        user.setRole(rs.getString("role"));
        user.setClassName(rs.getString("class_name"));
        user.setStatus(rs.getString("status"));
        user.setLoginFailCount(rs.getInt("login_fail_count"));
        Timestamp lock = rs.getTimestamp("lock_until");
        user.setLockUntil(lock == null ? null : lock.toLocalDateTime());
        Timestamp created = rs.getTimestamp("created_at");
        user.setCreatedAt(created == null ? null : created.toLocalDateTime());
        return user;
    }
}