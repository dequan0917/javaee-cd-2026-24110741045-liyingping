package com.score.entity;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 科目实体：科目独立成表，并记录任课教师（用于教师数据范围权限）。
 */
public class Subject implements Serializable {

    private static final long serialVersionUID = 1L;

    private long id;
    private String code;
    private String name;
    private BigDecimal credit;
    private String term;
    private long teacherId;
    private String teacherName;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getCredit() {
        return credit;
    }

    public void setCredit(BigDecimal credit) {
        this.credit = credit;
    }

    public String getTerm() {
        return term;
    }

    public void setTerm(String term) {
        this.term = term;
    }

    public long getTeacherId() {
        return teacherId;
    }

    public void setTeacherId(long teacherId) {
        this.teacherId = teacherId;
    }

    public String getTeacherName() {
        return teacherName;
    }

    public void setTeacherName(String teacherName) {
        this.teacherName = teacherName;
    }

    /**
     * @return 学分文本，例如 "4.0"
     */
    public String getCreditText() {
        return credit == null ? "" : credit.toPlainString();
    }

    /**
     * @return 下拉框展示文本，例如 "Java程序设计（CS101）"
     */
    public String getDisplayName() {
        return name + "（" + code + "）";
    }
}