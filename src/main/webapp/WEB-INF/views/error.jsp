<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>操作提示 - 班级学生成绩管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="errCode" value="${empty errorCode ? requestScope['javax.servlet.error.status_code'] : errorCode}"/>
<c:set var="errMsg" value="${empty errorMessage ? requestScope['javax.servlet.error.message'] : errorMessage}"/>

<div class="error-box">
    <div class="code"><c:out value="${empty errCode ? '出错了' : errCode}"/></div>
    <h1>
        <c:choose>
            <c:when test="${errCode == '403'}">无权访问</c:when>
            <c:when test="${errCode == '404'}">页面不存在</c:when>
            <c:when test="${errCode == '500'}">服务器内部错误</c:when>
            <c:otherwise>操作未能完成</c:otherwise>
        </c:choose>
    </h1>
    <p class="msg">
        <c:choose>
            <c:when test="${not empty errMsg}"><c:out value="${errMsg}"/></c:when>
            <c:otherwise>请求未能正常处理，请稍后重试。</c:otherwise>
        </c:choose>
    </p>
    <p class="hint">
        <c:choose>
            <c:when test="${not empty errorHint}"><c:out value="${errorHint}"/></c:when>
            <c:otherwise>如果问题持续出现，请联系任课教师或管理员。</c:otherwise>
        </c:choose>
    </p>
    <p>
        <c:choose>
            <c:when test="${sessionScope.loginUser.teacher}">
                <a class="btn btn-primary" href="${ctx}/teacher/score">返回教师端首页</a>
            </c:when>
            <c:when test="${sessionScope.loginUser.student}">
                <a class="btn btn-primary" href="${ctx}/student/score">返回学生端首页</a>
            </c:when>
        </c:choose>
        <a class="btn" href="javascript:history.back()">返回上一页</a>
        <a class="btn" href="${ctx}/login">回到登录页</a>
    </p>
</div>
</body>
</html>