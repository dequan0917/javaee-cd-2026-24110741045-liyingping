<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>学生端 · 我的成绩 - 班级学生成绩管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<div class="topbar">
    <div class="brand">班级学生成绩管理系统 · 课程设计版</div>
    <nav>
        <span class="user">
            学生：<c:out value="${sessionScope.loginUser.realName}"/>（<c:out value="${sessionScope.loginUser.username}"/>）
            <c:if test="${not empty sessionScope.loginUser.className}"> · <c:out value="${sessionScope.loginUser.className}"/></c:if>
        </span>
        <a class="logout" href="${ctx}/logout">退出登录</a>
    </nav>
</div>

<div class="container">

    <div class="stat-grid">
        <div class="stat-card">
            <div class="num">${summary.totalCount}</div>
            <div class="label">有效成绩科目数</div>
        </div>
        <div class="stat-card green">
            <div class="num">${summary.passCount}</div>
            <div class="label">及格科目数</div>
        </div>
        <div class="stat-card red">
            <div class="num">${summary.failCount}</div>
            <div class="label">不及格科目数</div>
        </div>
        <div class="stat-card orange">
            <div class="num">${summary.averageText}</div>
            <div class="label">算术平均分</div>
        </div>
    </div>

    <div class="stat-grid">
        <div class="stat-card">
            <div class="num">${summary.weightedAverageText}</div>
            <div class="label">学分加权平均分</div>
        </div>
        <div class="stat-card green">
            <div class="num">${summary.passRateText}%</div>
            <div class="label">及格率</div>
        </div>
        <div class="stat-card orange">
            <div class="num">${summary.earnedCreditsText}</div>
            <div class="label">已获学分（及格科目）</div>
        </div>
        <div class="stat-card">
            <div class="num"><c:out value="${summary.className}"/></div>
            <div class="label">行政班级</div>
        </div>
    </div>

    <div class="card">
        <h2>我的成绩 <span class="sub">只展示本人有效成绩，已作废记录不展示、不计入统计；数据只取自当前登录会话</span></h2>
        <div class="table-wrap">
            <table class="table">
                <thead>
                <tr>
                    <th>科目代码</th>
                    <th>科目名称</th>
                    <th class="num">学分</th>
                    <th class="num">成绩</th>
                    <th class="center">是否及格</th>
                    <th>考试日期</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="s" items="${scores}">
                    <tr>
                        <td><c:out value="${s.subjectCode}"/></td>
                        <td><c:out value="${s.subjectName}"/></td>
                        <td class="num">${s.creditText}</td>
                        <td class="num"><b>${s.scoreText}</b></td>
                        <td class="center">
                            <span class="badge ${s.passed ? 'badge-normal' : 'badge-fail'}">
                                <c:choose><c:when test="${s.passed}">及格</c:when><c:otherwise>不及格</c:otherwise></c:choose>
                            </span>
                        </td>
                        <td class="nowrap"><c:out value="${s.examDateText}"/></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty scores}">
                    <tr><td colspan="6" class="empty">暂无成绩记录</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </div>

</div>
</body>
</html>