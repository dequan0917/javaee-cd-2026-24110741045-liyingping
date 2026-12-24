package com.score.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Locale;

/**
 * 按科目统计结果（只统计状态为有效的成绩）。
 */
public class SubjectStat implements Serializable {

    private static final long serialVersionUID = 1L;

    private long subjectId;
    private String subjectCode;
    private String subjectName;
    private BigDecimal credit;

    private int count;
    private double average;
    private int passCount;
    private double passRate;
    private double maxScore;
    private double minScore;

    public String getAverageText() {
        return String.format(Locale.ROOT, "%.2f", average);
    }

    public String getPassRateText() {
        return String.format(Locale.ROOT, "%.2f", passRate);
    }

    public String getMaxScoreText() {
        return String.format(Locale.ROOT, "%.2f", maxScore);
    }

    public String getMinScoreText() {
        return String.format(Locale.ROOT, "%.2f", minScore);
    }

    public String getCreditText() {
        return credit == null ? "" : credit.toPlainString();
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

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }

    public double getAverage() {
        return average;
    }

    public void setAverage(double average) {
        this.average = average;
    }

    public int getPassCount() {
        return passCount;
    }

    public void setPassCount(int passCount) {
        this.passCount = passCount;
    }

    public double getPassRate() {
        return passRate;
    }

    public void setPassRate(double passRate) {
        this.passRate = passRate;
    }

    public double getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(double maxScore) {
        this.maxScore = maxScore;
    }

    public double getMinScore() {
        return minScore;
    }

    public void setMinScore(double minScore) {
        this.minScore = minScore;
    }
}