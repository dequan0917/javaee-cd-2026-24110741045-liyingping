package com.score.entity;

import java.io.Serializable;
import java.util.Locale;

/**
 * 学生成绩排名行：按学分加权平均分降序排列。
 */
public class StudentRank implements Serializable {

    private static final long serialVersionUID = 1L;

    private int rank;
    private long studentId;
    private String studentNo;
    private String studentName;
    private String className;
    private int count;
    private int passCount;
    private int failCount;
    private double weightedAverage;
    private double passRate;

    public String getWeightedAverageText() {
        return String.format(Locale.ROOT, "%.2f", weightedAverage);
    }

    public String getPassRateText() {
        return String.format(Locale.ROOT, "%.2f", passRate);
    }

    public int getRank() {
        return rank;
    }

    public void setRank(int rank) {
        this.rank = rank;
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

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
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
}