package com.score.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CsvUtil 单元测试：转义、BOM、CSV 注入防护。
 */
class CsvUtilTest {

    @Test
    @DisplayName("普通字段原样输出，BOM 位于开头，行分隔为 CRLF")
    void plainBuild() {
        List<String> headers = Arrays.asList("学号", "姓名");
        List<List<String>> rows = new ArrayList<List<String>>();
        rows.add(Arrays.asList("20230001", "李小明"));
        String csv = CsvUtil.build(headers, rows);
        assertTrue(csv.startsWith("\uFEFF"));
        assertEquals("\uFEFF学号,姓名\r\n20230001,李小明\r\n", csv);
    }

    @Test
    @DisplayName("逗号、双引号、换行、前后空格触发引号包裹，内部引号双写")
    void escapeSpecial() {
        assertEquals("\"a,b\"", CsvUtil.escape("a,b"));
        assertEquals("\"他说\"\"你好\"\"\"", CsvUtil.escape("他说\"你好\""));
        assertEquals("\"第一行\n第二行\"", CsvUtil.escape("第一行\n第二行"));
        assertEquals("\" 前后有空格 \"", CsvUtil.escape(" 前后有空格 "));
        assertEquals("正常文本", CsvUtil.escape("正常文本"));
        assertEquals("", CsvUtil.escape(null));
    }

    @Test
    @DisplayName("以 = + - @ 开头的内容前加单引号，防止在表格软件中被当作公式执行")
    void formulaInjection() {
        assertEquals("'=1+1", CsvUtil.escape("=1+1"));
        assertEquals("'+cmd", CsvUtil.escape("+cmd"));
        assertEquals("'-2", CsvUtil.escape("-2"));
        assertEquals("'@SUM(A1)", CsvUtil.escape("@SUM(A1)"));
    }
}