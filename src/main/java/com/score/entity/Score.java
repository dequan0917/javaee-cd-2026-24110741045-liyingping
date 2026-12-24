package com.score.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 成绩实体（查询时带上学生、科目、任课教师等展示字段）。
 */
public class Score implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 及格线：60 分 */
    public static final double PASS_LINE = 60.0;

    /** 有效成绩 */
    public static final String STATUS_NORMAL = "NORMAL";

    /** 已作废成绩（不计入统计与个人汇总） */
    public static final String STATUS_VOID = "VOID";

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private long id;
    private long studentId;
    private String studentNo;
    private String studentName;
    private String className;

    private long subjectId;
    private String subjectCode;
    private String subjectName;
    private BigDecimal credit;
    private long subjectTeacherId;

    private BigDecimal score;
    private LocalDate examDate;
    private String status;

    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public boolean isNormal() {
        return STATUS_NORMAL.equals(status);
    }

    public boolean isVoid() {
        return STATUS_VOID.equals(status);
    }

    /** 是否及格（分数 >= 60），供页面直接判断 */
    public boolean isPassed() {
        return score != null && score.doubleValue() >= PASS_LINE;
    }

    public String getScoreText() {
        return score == null ? "" : score.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public String getExamDateText() {
        return examDate == null ? "" : examDate.format(DATE_FMT);
    }

    public String getStatusText() {
        return isNormal() ? "有效" : "已作废";
    }

    public String getCreatedAtText() {
        return createdAt == null ? "" : createdAt.format(TIME_FMT);
    }

    public String getUpdatedAtText() {
        return updatedAt == null ? "" : updatedAt.format(TIME_FMT);
    }

    public String getCreditText() {
        return credit == null ? "" : credit.toPlainString();
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getStudentId() {
        return studentId;
    }

    public void setStudentId(long studentId) {
        this.studentId = studentId;
    }

    public String getStudentNo() {
        return studentNo;
    }

    public void setStudentNo(String studentNo) {
        this.studentNo = studentNo;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(long subjectId) {
        this.subjectId = subjectId;
    }

    public String getSubjectCode() {
        return subjectCode;
    }

    public void setSubjectCode(String subjectCode) {
        this.subjectCode = subjectCode;
    }

    public String getSubjectName() {
        return subjectName;
    }

    public void setSubjectName(String subjectName) {
        this.subjectName = subjectName;
    }

    public BigDecimal getCredit() {
        return credit;
    }

    public void setCredit(BigDecimal credit) {
        this.credit = credit;
    }

    public long getSubjectTeacherId() {
        return subjectTeacherId;
    }

    public void setSubjectTeacherId(long subjectTeacherId) {
        this.subjectTeacherId = subjectTeacherId;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public LocalDate getExamDate() {
        return examDate;
    }

    public void setExamDate(LocalDate examDate) {
        this.examDate = examDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}