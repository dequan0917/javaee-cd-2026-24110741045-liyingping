package com.score.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * JDBC 工具类：全工程唯一直接接触 DriverManager 的地方。
 * <p>
 * 职责：从 classpath 读取 {@code db.properties}（模板见 {@code db.properties.example}），
 * 加载 MySQL 驱动，并按需返回连接。支持环境变量 {@code DB_URL / DB_USERNAME / DB_PASSWORD}
 * 覆盖配置文件，便于在部署环境中不把口令写进仓库。
 * </p>
 * <p>
 * 事务由业务层（Service）通过 {@link #getConnection()} 获取连接后自行控制：
 * {@code setAutoCommit(false) → commit() / rollback()}；本类不提供连接池，
 * 这是教学规模下的有意取舍，原因见架构设计说明书 ADR-006。
 * </p>
 */
public final class DBUtil {

    private static final String CONFIG_FILE = "db.properties";

    private static String url;
    private static String username;
    private static String password;
    private static boolean initialized = false;

    private DBUtil() {
    }

    private static synchronized void init() throws SQLException {
        if (initialized) {
            return;
        }
        Properties props = new Properties();
        try (InputStream in = DBUtil.class.getClassLoader().getResourceAsStream(CONFIG_FILE)) {
            if (in == null) {
                throw new SQLException("classpath 下找不到数据库配置文件 " + CONFIG_FILE
                        + "，请复制 src/main/resources/db.properties.example 为 db.properties 并填写本机数据库信息。");
            }
            props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new SQLException("读取数据库配置文件 " + CONFIG_FILE + " 失败：" + e.getMessage(), e);
        }

        String driver = required(props, "jdbc.driver");
        url = required(props, "jdbc.url");
        username = required(props, "jdbc.username");
        password = props.getProperty("jdbc.password", "");

        try {
            Class.forName(driver);
        } catch (ClassNotFoundException e) {
            throw new SQLException("数据库驱动 " + driver + " 加载失败，请检查 pom.xml 中的 mysql-connector-j 依赖。", e);
        }

        // 部署加固：环境变量优先于配置文件，仓库中无需保存任何口令
        String envUrl = System.getenv("DB_URL");
        String envUser = System.getenv("DB_USERNAME");
        String envPassword = System.getenv("DB_PASSWORD");
        if (envUrl != null && !envUrl.trim().isEmpty()) {
            url = envUrl.trim();
        }
        if (envUser != null && !envUser.trim().isEmpty()) {
            username = envUser.trim();
        }
        if (envPassword != null) {
            password = envPassword;
        }
        initialized = true;
    }

    private static String required(Properties props, String key) throws SQLException {
        String value = props.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            throw new SQLException("数据库配置文件 " + CONFIG_FILE + " 中缺少必填项：" + key);
        }
        return value.trim();
    }

    /**
     * 获取一个数据库连接，调用方负责关闭（推荐 try-with-resources）。
     *
     * @return JDBC 连接
     * @throws SQLException 初始化失败或连接失败时抛出
     */
    public static Connection getConnection() throws SQLException {
        init();
        try {
            return DriverManager.getConnection(url, username, password);
        } catch (SQLException e) {
            throw new SQLException("连接数据库失败（" + url + "）：" + e.getMessage()
                    + "。请确认 MySQL 已启动、已执行 db/score_management_cd.sql 并核对 db.properties。", e);
        }
    }
}