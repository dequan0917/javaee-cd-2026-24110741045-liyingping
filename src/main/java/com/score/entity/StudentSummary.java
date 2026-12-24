package com.score.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Locale;

/**
 * 学生个人成绩汇总（仅统计状态为有效的成绩）。
 */
public class StudentSummary implements Serializable {

    private static final long serialVersionUID = 1L;

    private long studentId;
    private String studentNo;
    private String studentName;
    private String className;

    private int totalCount;
    private int passCount;
    private int failCount;
    private double average;
    private double weightedAverage;
    private double passRate;
    private BigDecimal earnedCredits = BigDecimal.ZERO;

    public String getAverageText() {
        return String.format(Locale.ROOT, "%.2f", average);
    }

    public String getWeightedAverageText() {
        return String.format(Locale.ROOT, "%.2f", weightedAverage);
    }

    public String getPassRateText() {
        return String.format(Locale.ROOT, "%.2f", passRate);
    }

    public String getEarnedCreditsText() {
        return earnedCredits == null ? "0" : earnedCredits.stripTrailingZeros().toPlainString();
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

    public int getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(int totalCount) {
        this.totalCount = totalCount;
    }

    public int getPassCount() {
        return passCount;
    }

    public void setPassCount(int passCount) {
        this.passCount = passCount;
    }

    public int getFailCount() {
        return failCount;
    }

    public void setFailCount(int failCount) {
        this.failCount = failCount;
    }

    public double getAverage() {
        return average;
    }

    public void setAverage(double average) {
        this.average = average;
    }

    public double getWeightedAverage() {
        return weightedAverage;
    }

    public void setWeightedAverage(double weightedAverage) {
        this.weightedAverage = weightedAverage;
    }

    public double getPassRate() {
        return passRate;
    }

    public void setPassRate(double passRate) {
        this.passRate = passRate;
    }

    public BigDecimal getEarnedCredits() {
        return earnedCredits;
    }

    public void setEarnedCredits(BigDecimal earnedCredits) {
        this.earnedCredits = earnedCredits;
    }
}