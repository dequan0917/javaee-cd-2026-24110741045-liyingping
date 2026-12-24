package com.score.dao;

import com.score.entity.Subject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * 科目数据访问对象。
 */
public class SubjectDao {

    private static final String BASE_SELECT =
            "SELECT sub.id, sub.code, sub.name, sub.credit, sub.term, sub.teacher_id, u.real_name AS teacher_name "
                    + "FROM subject sub JOIN `user` u ON sub.teacher_id = u.id ";

    /**
     * 查询某教师任教的所有科目，按科目代码排序。
     */
    public List<Subject> findByTeacherId(Connection conn, long teacherId) throws SQLException {
        String sql = BASE_SELECT + "WHERE sub.teacher_id = ? ORDER BY sub.code ASC";
        List<Subject> list = new ArrayList<Subject>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    /**
     * 按主键查询科目。
     */
    public Subject findById(Connection conn, long id) throws SQLException {
        String sql = BASE_SELECT + "WHERE sub.id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    private Subject mapRow(ResultSet rs) throws SQLException {
        Subject subject = new Subject();
        subject.setId(rs.getLong("id"));
        subject.setCode(rs.getString("code"));
        subject.setName(rs.getString("name"));
        subject.setCredit(rs.getBigDecimal("credit"));
        subject.setTerm(rs.getString("term"));
        subject.setTeacherId(rs.getLong("teacher_id"));
        subject.setTeacherName(rs.getString("teacher_name"));
        return subject;
    }
}