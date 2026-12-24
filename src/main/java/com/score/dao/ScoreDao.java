package com.score.dao;

import com.score.entity.Score;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 成绩数据访问对象。
 * <p>
 * 说明：
 * <ul>
 *   <li>只查明细，不使用 COUNT/AVG/SUM 等 SQL 聚合函数——统计与排名在 Service 层用 Java 循环计算；</li>
 *   <li>查询统一 JOIN 学生、科目，带出展示字段与 subject.teacher_id，供数据范围权限判断；</li>
 *   <li>所有写操作都需要传入事务中的 {@link Connection}，由 Service 统一提交或回滚。</li>
 * </ul>
 * </p>
 */
public class ScoreDao {

    private static final String BASE_SELECT =
            "SELECT sc.id, sc.student_id, u.username AS student_no, u.real_name AS student_name, u.class_name, "
                    + "sc.subject_id, sub.code AS subject_code, sub.name AS subject_name, sub.credit, "
                    + "sub.teacher_id AS subject_teacher_id, sc.score, sc.exam_date, sc.status, "
                    + "sc.created_by, sc.created_at, sc.updated_at "
                    + "FROM score sc "
                    + "JOIN `user` u ON sc.student_id = u.id "
                    + "JOIN subject sub ON sc.subject_id = sub.id ";

    /**
     * 按教师数据范围查询成绩明细，可叠加科目、状态、关键字筛选。
     *
     * @param conn      数据库连接
     * @param teacherId 当前登录教师 id（只返回其任教科目下的成绩）
     * @param subjectId 科目 id，null 表示不限
     * @param keyword   关键字（学号 / 姓名 / 科目名称 / 科目代码），空表示不限
     * @param status    状态 NORMAL / VOID，空表示不限
     * @return 成绩列表
     * @throws SQLException 数据库访问异常
     */
    public List<Score> findByTeacher(Connection conn, long teacherId, Long subjectId,
                                     String keyword, String status) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SELECT).append("WHERE sub.teacher_id = ? ");
        List<Object> params = new ArrayList<Object>();
        params.add(teacherId);
        if (subjectId != null) {
            sql.append("AND sc.subject_id = ? ");
            params.add(subjectId);
        }
        if (status != null && !status.isEmpty()) {
            sql.append("AND sc.status = ? ");
            params.add(status);
        }
        if (keyword != null && !keyword.isEmpty()) {
            sql.append("AND (u.username LIKE ? OR u.real_name LIKE ? OR sub.name LIKE ? OR sub.code LIKE ?) ");
            String like = "%" + keyword + "%";
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }
        sql.append("ORDER BY sc.status ASC, u.username ASC, sub.code ASC, sc.exam_date DESC, sc.id DESC");

        List<Score> list = new ArrayList<Score>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    /**
     * 查询某个学生的有效成绩（学生端使用；学生端只传入 Session 中的本人 id）。
     */
    public List<Score> findNormalByStudentId(Connection conn, long studentId) throws SQLException {
        String sql = BASE_SELECT + "WHERE sc.student_id = ? AND sc.status = ? "
                + "ORDER BY sc.exam_date DESC, sub.code ASC, sc.id DESC";
        List<Score> list = new ArrayList<Score>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setString(2, Score.STATUS_NORMAL);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    /**
     * 按主键查询成绩（带学生、科目、任课教师信息）。
     */
    public Score findById(Connection conn, long id) throws SQLException {
        String sql = BASE_SELECT + "WHERE sc.id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    /**
     * 按“学生 + 科目 + 考试日期”查询是否已存在记录（含已作废记录，因为唯一键不区分状态）。
     */
    public Score findByStudentSubjectDate(Connection conn, long studentId, long subjectId, LocalDate examDate)
            throws SQLException {
        String sql = "SELECT id, student_id, subject_id, score, exam_date, status FROM score "
                + "WHERE student_id = ? AND subject_id = ? AND exam_date = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, subjectId);
            ps.setDate(3, Date.valueOf(examDate));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Score score = new Score();
                score.setId(rs.getLong("id"));
                score.setStudentId(rs.getLong("student_id"));
                score.setSubjectId(rs.getLong("subject_id"));
                score.setScore(rs.getBigDecimal("score"));
                score.setExamDate(rs.getDate("exam_date").toLocalDate());
                score.setStatus(rs.getString("status"));
                return score;
            }
        }
    }

    /**
     * 新增一条有效成绩。
     *
     * @return 自增主键
     */
    public long insert(Connection conn, Score score) throws SQLException {
        String sql = "INSERT INTO score (student_id, subject_id, score, exam_date, status, created_by) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, score.getStudentId());
            ps.setLong(2, score.getSubjectId());
            ps.setBigDecimal(3, score.getScore());
            ps.setDate(4, Date.valueOf(score.getExamDate()));
            ps.setString(5, Score.STATUS_NORMAL);
            if (score.getCreatedBy() == null) {
                ps.setNull(6, java.sql.Types.BIGINT);
            } else {
                ps.setLong(6, score.getCreatedBy());
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new SQLException("新增成绩后未能获取自增主键");
            }
        }
    }

    /**
     * 修改有效成绩的分数与考试日期；带 status = NORMAL 条件，防止并发下改到已作废记录。
     *
     * @return 受影响行数（1 成功，0 说明状态已变化）
     */
    public int updateScore(Connection conn, long id, java.math.BigDecimal newScore, LocalDate newExamDate)
            throws SQLException {
        String sql = "UPDATE score SET score = ?, exam_date = ? WHERE id = ? AND status = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, newScore);
            ps.setDate(2, Date.valueOf(newExamDate));
            ps.setLong(3, id);
            ps.setString(4, Score.STATUS_NORMAL);
            return ps.executeUpdate();
        }
    }

    /**
     * 状态流转：带“期望的原状态”条件，防止并发重复作废 / 重复恢复。
     *
     * @return 受影响行数（1 成功，0 说明状态已被其他请求改变）
     */
    public int updateStatus(Connection conn, long id, String expectedStatus, String newStatus) throws SQLException {
        String sql = "UPDATE score SET status = ? WHERE id = ? AND status = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newStatus);
            ps.setLong(2, id);
            ps.setString(3, expectedStatus);
            return ps.executeUpdate();
        }
    }

    private void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object p = params.get(i);
            int idx = i + 1;
            if (p instanceof Long) {
                ps.setLong(idx, (Long) p);
            } else if (p instanceof Integer) {
                ps.setInt(idx, (Integer) p);
            } else {
                ps.setString(idx, String.valueOf(p));
            }
        }
    }

    private Score mapRow(ResultSet rs) throws SQLException {
        Score s = new Score();
        s.setId(rs.getLong("id"));
        s.setStudentId(rs.getLong("student_id"));
        s.setStudentNo(rs.getString("student_no"));
        s.setStudentName(rs.getString("student_name"));
        s.setClassName(rs.getString("class_name"));
        s.setSubjectId(rs.getLong("subject_id"));
        s.setSubjectCode(rs.getString("subject_code"));
        s.setSubjectName(rs.getString("subject_name"));
        s.setCredit(rs.getBigDecimal("credit"));
        s.setSubjectTeacherId(rs.getLong("subject_teacher_id"));
        s.setScore(rs.getBigDecimal("score"));
        s.setExamDate(rs.getDate("exam_date").toLocalDate());
        s.setStatus(rs.getString("status"));
        long createdBy = rs.getLong("created_by");
        s.setCreatedBy(rs.wasNull() ? null : Long.valueOf(createdBy));
        Timestamp createdAt = rs.getTimestamp("created_at");
        s.setCreatedAt(createdAt == null ? null : createdAt.toLocalDateTime());
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        s.setUpdatedAt(updatedAt == null ? null : updatedAt.toLocalDateTime());
        return s;
    }
}