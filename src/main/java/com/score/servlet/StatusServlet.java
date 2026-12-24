package com.score.servlet;

import com.score.util.DBUtil;
import com.score.util.TextUtil;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 环境自检 / 健康检查 Servlet：一个类映射两个地址，均无需登录。
 * <ul>
 *   <li>{@code /hello}：输出服务器时间、Servlet 初始化时间、上下文路径、Java / Tomcat 版本与请求参数回显；</li>
 *   <li>{@code /health}：在 /hello 基础上尝试获取数据库连接，显示数据库状态 UP / DOWN 与连接详情；</li>
 *   <li>init / doGet / destroy 各写一条容器日志，用于观察 Servlet 生命周期。</li>
 * </ul>
 */
public class StatusServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final LocalDateTime INIT_TIME = LocalDateTime.now();

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public void init() throws ServletException {
        getServletContext().log("[状态页] init() 执行，Servlet 初始化时间：" + INIT_TIME.format(TIME_FMT));
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        resp.setContentType("text/html;charset=UTF-8");

        String name = TextUtil.trim(req.getParameter("name"));
        if (name.isEmpty()) {
            name = "同学";
        }
        String path = req.getServletPath();
        boolean healthMode = "/health".equals(path);
        getServletContext().log("[状态页] doGet() 被调用，path=" + path + "，name=" + name);

        String dbStatus = "未检查";
        String dbDetail = "";
        if (healthMode) {
            try (Connection conn = DBUtil.getConnection()) {
                if (conn.isValid(3)) {
                    dbStatus = "UP";
                    dbDetail = "数据库连接正常：" + conn.getMetaData().getURL();
                } else {
                    dbStatus = "DOWN";
                    dbDetail = "连接已获取，但 isValid(3) 返回 false";
                }
            } catch (Exception e) {
                dbStatus = "DOWN";
                dbDetail = e.getMessage();
                getServletContext().log("[状态页] 数据库健康检查失败", e);
            }
        }

        PrintWriter out = resp.getWriter();
        out.println("<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">");
        out.println("<title>服务状态 - 班级学生成绩管理系统</title>");
        out.println("<style>body{font-family:'Microsoft YaHei',sans-serif;background:#eef2f7;margin:0;padding:40px;}"
                + ".box{max-width:780px;margin:0 auto;background:#fff;border-radius:10px;padding:28px 30px;"
                + "box-shadow:0 2px 12px rgba(30,60,114,.12);}"
                + "h1{font-size:20px;color:#1e3c72;margin:0 0 18px;}"
                + "table{border-collapse:collapse;width:100%;font-size:14px;}"
                + "td{padding:9px 10px;border-bottom:1px solid #e6edf5;}"
                + "td.k{width:180px;color:#5a6b7f;background:#f7fafc;}"
                + ".ok{color:#2f855a;font-weight:700}.bad{color:#c53030;font-weight:700}"
                + ".foot{margin-top:16px;font-size:12px;color:#8494a8}</style></head><body><div class=\"box\">");
        out.println("<h1>" + (healthMode ? "部署健康检查（/health）" : "Hello, " + TextUtil.escapeHtml(name) + "！（/hello）") + "</h1>");
        out.println("<table>");
        row(out, "当前服务器时间", LocalDateTime.now().format(TIME_FMT));
        row(out, "Servlet 初始化时间", INIT_TIME.format(TIME_FMT));
        row(out, "应用上下文路径", req.getContextPath());
        row(out, "当前请求地址", req.getRequestURI());
        row(out, "Servlet 路径", path);
        row(out, "Java 版本", System.getProperty("java.version"));
        row(out, "Java 虚拟机", System.getProperty("java.vm.name"));
        row(out, "服务器信息", getServletContext().getServerInfo());
        row(out, "请求参数 name", TextUtil.escapeHtml(name));
        if (healthMode) {
            String cls = "UP".equals(dbStatus) ? "ok" : "bad";
            out.println("<tr><td class=\"k\">数据库状态</td><td><span class=\"" + cls + "\">"
                    + TextUtil.escapeHtml(dbStatus) + "</span><br>" + TextUtil.escapeHtml(dbDetail) + "</td></tr>");
        }
        out.println("</table>");
        out.println("<p class=\"foot\">/hello 验证 Servlet 与中文编码；/health 额外验证数据库 score_management_cd 连通性。</p>");
        out.println("</div></body></html>");
    }

    private void row(PrintWriter out, String key, String value) {
        out.println("<tr><td class=\"k\">" + key + "</td><td>" + (value == null ? "" : value) + "</td></tr>");
    }

    @Override
    public void destroy() {
        getServletContext().log("[状态页] destroy() 执行，Servlet 实例即将销毁");
    }
}