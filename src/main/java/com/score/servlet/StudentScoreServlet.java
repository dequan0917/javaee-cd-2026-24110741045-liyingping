package com.score.servlet;

import com.score.entity.User;
import com.score.exception.BusinessException;
import com.score.filter.AuthFilter;
import com.score.service.ScoreService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;

/**
 * 学生端成绩查询 Servlet，映射 /student/score。
 * <p>
 * 安全设计：查询条件只来自 Session 中的登录用户 id，绝不读取浏览器传来的 studentId 参数；
 * 页面只展示有效成绩，已作废记录不展示、不计入个人汇总。
 * </p>
 */
public class StudentScoreServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String VIEW = "/WEB-INF/views/student/index.jsp";

    private final ScoreService scoreService = new ScoreService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        User loginUser = (User) (session == null ? null : session.getAttribute(AuthFilter.LOGIN_USER));
        if (loginUser == null || !loginUser.isStudent()) {
            resp.sendRedirect(req.getContextPath() + "/login?expired=1");
            return;
        }
        try {
            req.setAttribute("summary", scoreService.getStudentSummary(loginUser.getId()));
            req.setAttribute("scores", scoreService.listStudentScores(loginUser.getId()));
            req.getRequestDispatcher(VIEW).forward(req, resp);
        } catch (BusinessException e) {
            req.setAttribute("errorMessage", e.getMessage());
            req.setAttribute("errorHint", "请返回首页重试，或联系任课教师核对账号。");
            req.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(req, resp);
        } catch (SQLException e) {
            log("学生端查询成绩失败，studentId=" + loginUser.getId(), e);
            req.setAttribute("errorMessage", "查询成绩失败：数据库访问异常，请稍后重试。");
            req.setAttribute("errorHint", "如果持续失败，请联系任课教师检查数据库服务。");
            req.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        doGet(req, resp);
    }
}