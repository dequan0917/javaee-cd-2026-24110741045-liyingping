<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>登录 - 班级学生成绩管理系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body class="login-page">
<div class="login-box">
    <h1>班级学生成绩管理系统</h1>
    <p class="subtitle">Java EE 及高级开发课程设计 · 课程设计版</p>

    <c:if test="${not empty infoMessage}">
        <div class="alert alert-info"><c:out value="${infoMessage}"/></div>
    </c:if>
    <c:if test="${not empty errorMessage}">
        <div class="alert alert-error"><c:out value="${errorMessage}"/></div>
    </c:if>

    <form method="post" action="${pageContext.request.contextPath}/login" autocomplete="off">
        <input type="hidden" name="_csrf" value="${sessionScope.csrfToken}">
        <label>账号
            <input type="text" name="username" maxlength="50" required autofocus
                   value="<c:out value='${username}'/>" placeholder="教师：teacher1　学生：20230001">
        </label>
        <label>密码
            <input type="password" name="password" maxlength="50" required placeholder="演示密码：123456">
        </label>
        <button type="submit" class="btn btn-primary btn-block">登 录</button>
    </form>

    <div class="demo-hint">
        演示账号（密码均为 123456）：<br>
        教师：<b>teacher1</b>（张伟，任教 Java程序设计 / 数据库原理）、<b>teacher2</b>（李娜，任教 数据结构 / 高等数学）<br>
        学生：<b>20230001</b> 李小明、<b>20230002</b> 王小华、<b>20230003</b> 赵小雨、<b>20230004</b> 陈小满<br>
        连续输错密码 5 次将锁定 10 分钟。
    </div>
</div>
</body>
</html>