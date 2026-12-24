package com.score.dao;

import com.score.entity.ScoreAudit;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * 成绩操作审计数据访问对象：只提供插入与查询，不提供修改与删除（审计记录不可变）。
 */
public class ScoreAuditDao {

    /**
     * 写入一条审计记录（必须与成绩变更在同一事务内）。
     */
    public void insert(Connection conn, ScoreAudit audit) throws SQLException {
        String sql = "INSERT INTO score_audit (score_id, action, old_score, new_score, old_exam_date, new_exam_date, "
                + "old_status, new_status, reason, operator_id, operator_name) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, audit.getScoreId());
            ps.setString(2, audit.getAction());
            ps.setBigDecimal(3, audit.getOldScore());
            ps.setBigDecimal(4, audit.getNewScore());
            if (audit.getOldExamDate() == null) {
                ps.setNull(5, java.sql.Types.DATE);
            } else {
                ps.setDate(5, Date.valueOf(audit.getOldExamDate()));
            }
            if (audit.getNewExamDate() == null) {
                ps.setNull(6, java.sql.Types.DATE);
            } else {
                ps.setDate(6, Date.valueOf(audit.getNewExamDate()));
            }
            ps.setString(7, audit.getOldStatus());
            ps.setString(8, audit.getNewStatus());
            ps.setString(9, audit.getReason());
            ps.setLong(10, audit.getOperatorId());
            ps.setString(11, audit.getOperatorName());
            ps.executeUpdate();
        }
    }

    /**
     * 查询某教师任教科目下最近的审计记录（按时间倒序）。
     *
     * @param conn      数据库连接
     * @param teacherId 教师 id
     * @param limit     最大返回条数
     * @return 审计记录列表
     * @throws SQLException 数据库访问异常
     */
    public List<ScoreAudit> findByTeacher(Connection conn, long teacherId, int limit) throws SQLException {
        String sql = "SELECT a.id, a.score_id, a.action, a.old_score, a.new_score, a.old_exam_date, a.new_exam_date, "
                + "a.old_status, a.new_status, a.reason, a.operator_id, a.operator_name, a.created_at, "
                + "stu.username AS student_no, stu.real_name AS student_name, sub.name AS subject_name "
                + "FROM score_audit a "
                + "JOIN score sc ON a.score_id = sc.id "
                + "JOIN subject sub ON sc.subject_id = sub.id "
                + "JOIN `user` stu ON sc.student_id = stu.id "
                + "WHERE sub.teacher_id = ? "
                + "ORDER BY a.created_at DESC, a.id DESC LIMIT ?";
        List<ScoreAudit> list = new ArrayList<ScoreAudit>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, teacherId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    private ScoreAudit mapRow(ResultSet rs) throws SQLException {
        ScoreAudit a = new ScoreAudit();
        a.setId(rs.getLong("id"));
        a.setScoreId(rs.getLong("score_id"));
        a.setAction(rs.getString("action"));
        a.setOldScore(rs.getBigDecimal("old_score"));
        a.setNewScore(rs.getBigDecimal("new_score"));
        Date oldDate = rs.getDate("old_exam_date");
        a.setOldExamDate(oldDate == null ? null : oldDate.toLocalDate());
        Date newDate = rs.getDate("new_exam_date");
        a.setNewExamDate(newDate == null ? null : newDate.toLocalDate());
        a.setOldStatus(rs.getString("old_status"));
        a.setNewStatus(rs.getString("new_status"));
        a.setReason(rs.getString("reason"));
        a.setOperatorId(rs.getLong("operator_id"));
        a.setOperatorName(rs.getString("operator_name"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        a.setCreatedAt(createdAt == null ? null : createdAt.toLocalDateTime());
        a.setStudentNo(rs.getString("student_no"));
        a.setStudentName(rs.getString("student_name"));
        a.setSubjectName(rs.getString("subject_name"));
        return a;
    }
}