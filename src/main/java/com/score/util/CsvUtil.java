package com.score.util;

import java.util.List;

/**
 * CSV 导出工具：按 RFC 4180 做字段转义，并在文件头写入 BOM，保证 Excel 打开中文不乱码。
 */
public final class CsvUtil {

    private static final String BOM = "\uFEFF";
    private static final String LINE_SEP = "\r\n";

    private CsvUtil() {
    }

    /**
     * 把表头与数据行拼成 CSV 文本。
     *
     * @param headers 表头
     * @param rows    数据行，每行长度应与表头一致
     * @return 带 BOM 的 CSV 文本
     */
    public static String build(List<String> headers, List<List<String>> rows) {
        StringBuilder sb = new StringBuilder(BOM);
        appendRow(sb, headers);
        for (List<String> row : rows) {
            appendRow(sb, row);
        }
        return sb.toString();
    }

    private static void appendRow(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escape(cells.get(i)));
        }
        sb.append(LINE_SEP);
    }

    /**
     * 字段转义：包含逗号、双引号、换行或前后空格时用双引号包裹，内部双引号写成两个双引号。
     * 以 = + - @ 开头的内容前加单引号，防止在表格软件中被当作公式执行（CSV 注入）。
     *
     * @param value 原始值
     * @return 可安全写入 CSV 的文本
     */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        String v = value;
        if (!v.isEmpty()) {
            char first = v.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@') {
                v = "'" + v;
            }
        }
        boolean needQuote = v.indexOf(',') >= 0 || v.indexOf('"') >= 0
                || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0
                || (!v.isEmpty() && (v.charAt(0) == ' ' || v.charAt(v.length() - 1) == ' '));
        if (!needQuote) {
            return v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}