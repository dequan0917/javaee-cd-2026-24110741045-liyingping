package com.score.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 成绩操作审计记录：新增 / 修改 / 作废 / 恢复 各生成一条，只增不改。
 */
public class ScoreAudit implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_VOID = "VOID";
    public static final String ACTION_RESTORE = "RESTORE";

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private long id;
    private long scoreId;
    private String action;
    private BigDecimal oldScore;
    private BigDecimal newScore;
    private LocalDate oldExamDate;
    private LocalDate newExamDate;
    private String oldStatus;
    private String newStatus;
    private String reason;
    private long operatorId;
    private String operatorName;
    private LocalDateTime createdAt;

    /** 展示字段：关联查询带出 */
    private String studentNo;
    private String studentName;
    private String subjectName;

    public String getActionText() {
        if (ACTION_CREATE.equals(action)) {
            return "新增";
        }
        if (ACTION_UPDATE.equals(action)) {
            return "修改";
        }
        if (ACTION_VOID.equals(action)) {
            return "作废";
        }
        if (ACTION_RESTORE.equals(action)) {
            return "恢复";
        }
        return action;
    }

    public String getOldScoreText() {
        return oldScore == null ? "—" : oldScore.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public String getNewScoreText() {
        return newScore == null ? "—" : newScore.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public String getOldExamDateText() {
        return oldExamDate == null ? "—" : oldExamDate.format(DATE_FMT);
    }

    public String getNewExamDateText() {
        return newExamDate == null ? "—" : newExamDate.format(DATE_FMT);
    }

    public String getStatusChangeText() {
        String from = statusText(oldStatus);
        String to = statusText(newStatus);
        if (from.equals(to)) {
            return from;
        }
        return from + " → " + to;
    }

    private String statusText(String status) {
        if (Score.STATUS_NORMAL.equals(status)) {
            return "有效";
        }
        if (Score.STATUS_VOID.equals(status)) {
            return "已作废";
        }
        return "—";
    }

    public String getCreatedAtText() {
        return createdAt == null ? "" : createdAt.format(TIME_FMT);
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getScoreId() {
        return scoreId;
    }

    public void setScoreId(long scoreId) {
        this.scoreId = scoreId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public BigDecimal getOldScore() {
        return oldScore;
    }

    public void setOldScore(BigDecimal oldScore) {
        this.oldScore = oldScore;
    }

    public BigDecimal getNewScore() {
        return newScore;
    }

    public void setNewScore(BigDecimal newScore) {
        this.newScore = newScore;
    }

    public LocalDate getOldExamDate() {
        return oldExamDate;
    }

    public void setOldExamDate(LocalDate oldExamDate) {
        this.oldExamDate = oldExamDate;
    }

    public LocalDate getNewExamDate() {
        return newExamDate;
    }

    public void setNewExamDate(LocalDate newExamDate) {
        this.newExamDate = newExamDate;
    }

    public String getOldStatus() {
        return oldStatus;
    }

    public void setOldStatus(String oldStatus) {
        this.oldStatus = oldStatus;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(String newStatus) {
        this.newStatus = newStatus;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public long getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(long operatorId) {
        this.operatorId = operatorId;
    }

    public String getOperatorName() {
        return operatorName;
    }

    public void setOperatorName(String operatorName) {
        this.operatorName = operatorName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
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

    public String getSubjectName() {
        return subjectName;
    }

    public void setSubjectName(String subjectName) {
        this.subjectName = subjectName;
    }
}