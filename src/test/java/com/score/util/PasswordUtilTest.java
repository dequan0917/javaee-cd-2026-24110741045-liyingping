package com.score.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PasswordUtil 单元测试：摘要格式、随机盐、校验正确性与健壮性。
 */
class PasswordUtilTest {

    @Test
    @DisplayName("hash 生成 pbkdf2_sha256$120000$盐$摘要 四段格式")
    void hashFormat() {
        String stored = PasswordUtil.hash("123456");
        String[] parts = stored.split("\\$");
        assertEquals(4, parts.length);
        assertEquals("pbkdf2_sha256", parts[0]);
        assertEquals("120000", parts[1]);
        assertTrue(parts[2].length() >= 20);
        assertTrue(parts[3].length() >= 40);
        // 数据库中不出现明文
        assertFalse(stored.contains("123456"));
    }

    @Test
    @DisplayName("同一明文两次加盐摘要不同，但都能校验通过")
    void randomSalt() {
        String a = PasswordUtil.hash("123456");
        String b = PasswordUtil.hash("123456");
        assertNotEquals(a, b);
        assertTrue(PasswordUtil.matches("123456", a));
        assertTrue(PasswordUtil.matches("123456", b));
    }

    @Test
    @DisplayName("错误密码、空值、损坏的摘要格式一律返回 false，不抛异常")
    void mismatchAndRobustness() {
        String stored = PasswordUtil.hash("123456");
        assertFalse(PasswordUtil.matches("654321", stored));
        assertFalse(PasswordUtil.matches("", stored));
        assertFalse(PasswordUtil.matches(null, stored));
        assertFalse(PasswordUtil.matches("123456", null));
        assertFalse(PasswordUtil.matches("123456", "123456"));
        assertFalse(PasswordUtil.matches("123456", "md5$abc"));
        assertFalse(PasswordUtil.matches("123456", "pbkdf2_sha256$0$c2FsdA==$ZHVtbXk="));
        assertFalse(PasswordUtil.matches("123456", "pbkdf2_sha256$abc$c2FsdA==$ZHVtbXk="));
        assertFalse(PasswordUtil.matches("123456", "pbkdf2_sha256$120000$@@@$@@@"));
    }

    @Test
    @DisplayName("hash 拒绝 null 明文")
    void hashNull() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hash(null));
    }
}