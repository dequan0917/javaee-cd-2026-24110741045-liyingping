package com.score.util;

/**
 * 文本与参数处理工具。
 */
public final class TextUtil {

    private TextUtil() {
    }

    public static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * 截断过长文本，用于拼接错误提示或导出前的兜底。
     *
     * @param value  原文本
     * @param maxLen 最大长度
     * @return 截断后的文本（null 原样返回）
     */
    public static String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen);
    }

    /**
     * 极简 HTML 转义：用于拼接到 HTML 属性或文本中的动态值。
     * 正常页面输出优先使用 JSTL {@code <c:out>}，本方法用于 Servlet 直接拼 HTML 的场景。
     *
     * @param value 原文本
     * @return 转义后的文本
     */
    public static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&#39;"); break;
                default: sb.append(ch);
            }
        }
        return sb.toString();
    }
}