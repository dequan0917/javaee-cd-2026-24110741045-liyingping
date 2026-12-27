package com.score.service;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * 连接提供者：把 Service 与静态 DBUtil 解耦，生产环境返回真实连接，
 * 单元测试可注入内存连接替身以验证事务提交与回滚。
 */
interface ConnectionProvider {

    Connection getConnection() throws SQLException;
}