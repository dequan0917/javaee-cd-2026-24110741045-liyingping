<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>教师端 · 成绩修改记录 - 班级学生成绩管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<div class="topbar">
    <div class="brand">班级学生成绩管理系统 · 课程设计版</div>
    <nav>
        <a href="${ctx}/teacher/score">成绩管理</a>
        <a class="active" href="${ctx}/teacher/audit">修改记录</a>
        <span class="user">教师：<c:out value="${sessionScope.loginUser.realName}"/>（<c:out value="${sessionScope.loginUser.username}"/>）</span>
        <a class="logout" href="${ctx}/logout">退出登录</a>
    </nav>
</div>

<div class="container">
    <div class="card">
        <h2>成绩修改记录（审计日志） <span class="sub">新增 / 修改 / 作废 / 恢复 全量留痕，只增不改；只显示本人任教科目下的记录，最多 200 条</span></h2>
        <div class="table-wrap">
            <table class="table">
                <thead>
                <tr>
                    <th>操作时间</th>
                    <th class="center">操作</th>
                    <th>学号</th>
                    <th>姓名</th>
                    <th>科目</th>
                    <th class="num">成绩变更</th>
                    <th>考试日期变更</th>
                    <th>状态变更</th>
                    <th>原因</th>
                    <th>操作人</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="a" items="${audits}">
                    <tr>
                        <td class="nowrap"><c:out value="${a.createdAtText}"/></td>
                        <td class="center">
                            <span class="badge ${a.action == 'VOID' ? 'badge-void' : (a.action == 'UPDATE' ? 'badge-fail' : 'badge-normal')}">
                                <c:out value="${a.actionText}"/>
                            </span>
                        </td>
                        <td><c:out value="${a.studentNo}"/></td>
                        <td><c:out value="${a.studentName}"/></td>
                        <td><c:out value="${a.subjectName}"/></td>
                        <td class="num nowrap">
                            <c:choose>
                                <c:when test="${a.action == 'CREATE'}">— → ${a.newScoreText}</c:when>
                                <c:when test="${a.action == 'UPDATE'}">${a.oldScoreText} → <b>${a.newScoreText}</b></c:when>
                                <c:otherwise>${a.newScoreText}（不变）</c:otherwise>
                            </c:choose>
                        </td>
                        <td class="nowrap">
                            <c:choose>
                                <c:when test="${a.action == 'UPDATE'}">${a.oldExamDateText} → ${a.newExamDateText}</c:when>
                                <c:otherwise>${a.newExamDateText}</c:otherwise>
                            </c:choose>
                        </td>
                        <td class="nowrap"><c:out value="${a.statusChangeText}"/></td>
                        <td><c:out value="${a.reason}"/></td>
                        <td class="nowrap"><c:out value="${a.operatorName}"/></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty audits}">
                    <tr><td colspan="10" class="empty">暂无操作记录</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
        <div class="pagination">
            <span>共 ${fn:length(audits)} 条记录</span>
            <span class="spacer"></span>
            <a class="btn btn-sm" href="${ctx}/teacher/score">返回成绩管理</a>
        </div>
    </div>
</div>
</body>
</html>