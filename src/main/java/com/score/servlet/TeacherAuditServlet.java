package com.score.servlet;

import com.score.entity.User;
import com.score.filter.AuthFilter;
import com.score.service.ScoreService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;

/**
 * 教师端成绩审计记录 Servlet，映射 /teacher/audit。
 * <p>只返回当前登录教师任教科目下的审计记录，按操作时间倒序，最多 200 条。</p>
 */
public class TeacherAuditServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String VIEW = "/WEB-INF/views/teacher/audit.jsp";

    private final ScoreService scoreService = new ScoreService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User teacher = (User) req.getSession().getAttribute(AuthFilter.LOGIN_USER);
        try {
            req.setAttribute("audits", scoreService.listAuditRecords(teacher.getId()));
            req.getRequestDispatcher(VIEW).forward(req, resp);
        } catch (SQLException e) {
            log("查询审计记录失败，teacherId=" + teacher.getId(), e);
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            req.setAttribute("errorCode", "500");
            req.setAttribute("errorMessage", "查询成绩修改记录失败：数据库访问异常。");
            req.setAttribute("errorHint", "请稍后重试；如果持续失败，请检查 MySQL 服务是否正常。");
            req.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        doGet(req, resp);
    }
}