package com.score.service;

import com.score.entity.Score;
import com.score.entity.StudentRank;
import com.score.entity.StudentSummary;
import com.score.entity.SubjectStat;
import com.score.entity.User;
import com.score.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ScoreService 纯逻辑单元测试：统计、排名、个人汇总、参数校验、分页、CSV 导出。
 * 不依赖数据库与 Web 容器，mvn test 即可运行。
 */
class ScoreServiceTest {

    private final ScoreService service = new ScoreService();

    // ---------- 构造测试数据 ----------

    private static Score score(long studentId, String studentNo, String studentName,
                               long subjectId, String code, String subjectName, String credit,
                               String value, String status) {
        Score s = new Score();
        s.setStudentId(studentId);
        s.setStudentNo(studentNo);
        s.setStudentName(studentName);
        s.setClassName("24软工一班");
        s.setSubjectId(subjectId);
        s.setSubjectCode(code);
        s.setSubjectName(subjectName);
        s.setCredit(new BigDecimal(credit));
        s.setSubjectTeacherId(1L);
        s.setScore(new BigDecimal(value));
        s.setExamDate(LocalDate.of(2026, 11, 10));
        s.setStatus(status);
        return s;
    }

    /** 3 名学生 × 3 门科目共 9 条有效成绩 + 1 条作废成绩（不应计入任何统计） */
    private List<Score> sampleScores() {
        List<Score> list = new ArrayList<Score>();
        // 李小明（id=3）
        list.add(score(3, "20230001", "李小明", 1, "CS101", "Java程序设计", "4.0", "92", Score.STATUS_NORMAL));
        list.add(score(3, "20230001", "李小明", 2, "CS102", "数据库原理", "3.5", "85.5", Score.STATUS_NORMAL));
        list.add(score(3, "20230001", "李小明", 3, "MA101", "高等数学", "4.0", "78", Score.STATUS_NORMAL));
        // 王小华（id=4）
        list.add(score(4, "20230002", "王小华", 1, "CS101", "Java程序设计", "4.0", "64", Score.STATUS_NORMAL));
        list.add(score(4, "20230002", "王小华", 2, "CS102", "数据库原理", "3.5", "58", Score.STATUS_NORMAL));
        list.add(score(4, "20230002", "王小华", 3, "MA101", "高等数学", "4.0", "55", Score.STATUS_NORMAL));
        // 赵小雨（id=5）
        list.add(score(5, "20230003", "赵小雨", 1, "CS101", "Java程序设计", "4.0", "88", Score.STATUS_NORMAL));
        list.add(score(5, "20230003", "赵小雨", 2, "CS102", "数据库原理", "3.5", "95", Score.STATUS_NORMAL));
        list.add(score(5, "20230003", "赵小雨", 3, "MA101", "高等数学", "4.0", "42", Score.STATUS_NORMAL));
        // 作废记录：不应计入任何统计
        list.add(score(5, "20230003", "赵小雨", 2, "CS102", "数据库原理", "3.5", "99", Score.STATUS_VOID));
        return list;
    }

    // ---------- 统计 ----------

    @Test
    @DisplayName("按科目统计：只统计有效记录，人数/平均分/及格率/最高最低分正确")
    void buildSubjectStats() {
        List<SubjectStat> stats = service.buildSubjectStats(sampleScores());
        assertEquals(3, stats.size());

        SubjectStat java = stats.get(0);
        assertEquals("CS101", java.getSubjectCode());
        assertEquals(3, java.getCount());
        assertEquals(81.33, java.getAverage(), 0.0001);
        assertEquals(3, java.getPassCount());
        assertEquals(100.00, java.getPassRate(), 0.0001);
        assertEquals("92.00", java.getMaxScoreText());
        assertEquals("64.00", java.getMinScoreText());

        SubjectStat db = stats.get(1);
        assertEquals("CS102", db.getSubjectCode());
        assertEquals(3, db.getCount());          // 作废的 99 分未计入，人数仍为 3
        assertEquals(79.50, db.getAverage(), 0.0001);
        assertEquals(2, db.getPassCount());
        assertEquals(66.67, db.getPassRate(), 0.0001);
        assertEquals(95.00, db.getMaxScore(), 0.0001);

        SubjectStat math = stats.get(2);
        assertEquals(58.33, math.getAverage(), 0.0001);
        assertEquals(1, math.getPassCount());
        assertEquals(33.33, math.getPassRate(), 0.0001);
        assertEquals(42.00, math.getMinScore(), 0.0001);
    }

    @Test
    @DisplayName("按科目统计：空列表与全作废列表返回空结果")
    void buildSubjectStatsEmpty() {
        assertTrue(service.buildSubjectStats(new ArrayList<Score>()).isEmpty());
        assertTrue(service.buildSubjectStats(null).isEmpty());

        List<Score> voidOnly = Arrays.asList(
                score(3, "20230001", "李小明", 1, "CS101", "Java程序设计", "4.0", "90", Score.STATUS_VOID));
        assertTrue(service.buildSubjectStats(voidOnly).isEmpty());
    }

    @Test
    @DisplayName("及格条数统计：只数有效且 >= 60 的记录")
    void countPass() {
        assertEquals(6, service.countPass(sampleScores()));
        assertEquals(0, service.countPass(null));
    }

    // ---------- 排名 ----------

    @Test
    @DisplayName("学生排名：按学分加权平均分降序，名次与不及格数正确")
    void buildRanking() {
        List<StudentRank> ranks = service.buildRanking(sampleScores());
        assertEquals(3, ranks.size());

        // 李小明：(92*4 + 85.5*3.5 + 78*4) / 11.5 = 85.15
        StudentRank first = ranks.get(0);
        assertEquals(1, first.getRank());
        assertEquals("李小明", first.getStudentName());
        assertEquals(85.15, first.getWeightedAverage(), 0.0001);
        assertEquals(100.00, first.getPassRate(), 0.0001);
        assertEquals(0, first.getFailCount());

        // 赵小雨：(88*4 + 95*3.5 + 42*4) / 11.5 = 74.13
        StudentRank second = ranks.get(1);
        assertEquals(2, second.getRank());
        assertEquals("赵小雨", second.getStudentName());
        assertEquals(74.13, second.getWeightedAverage(), 0.0001);
        assertEquals(2, second.getPassCount());
        assertEquals(1, second.getFailCount());
        assertEquals(66.67, second.getPassRate(), 0.0001);

        // 王小华：加权平均 59.04，2 门不及格
        StudentRank third = ranks.get(2);
        assertEquals(3, third.getRank());
        assertEquals("王小华", third.getStudentName());
        assertEquals(59.04, third.getWeightedAverage(), 0.0001);
        assertEquals(2, third.getFailCount());
        assertEquals(1, third.getPassCount());
        assertEquals(33.33, third.getPassRate(), 0.0001);
    }

    // ---------- 个人汇总 ----------

    @Test
    @DisplayName("学生个人汇总：平均分、加权平均分、及格率、已获学分正确，作废记录不计入")
    void summarizeStudent() {
        User user = new User();
        user.setId(3L);
        user.setUsername("20230001");
        user.setRealName("李小明");
        user.setClassName("24软工一班");
        user.setRole(User.ROLE_STUDENT);

        List<Score> scores = new ArrayList<Score>();
        scores.add(score(3, "20230001", "李小明", 1, "CS101", "Java程序设计", "4.0", "92", Score.STATUS_NORMAL));
        scores.add(score(3, "20230001", "李小明", 2, "CS102", "数据库原理", "3.5", "85.5", Score.STATUS_NORMAL));
        scores.add(score(3, "20230001", "李小明", 3, "MA101", "高等数学", "4.0", "78", Score.STATUS_NORMAL));
        scores.add(score(3, "20230001", "李小明", 1, "CS101", "Java程序设计", "4.0", "10", Score.STATUS_VOID));
        scores.add(score(3, "20230001", "李小明", 3, "MA101", "高等数学", "4.0", "30", Score.STATUS_VOID));

        StudentSummary summary = service.summarizeStudent(user, scores);
        assertEquals(3, summary.getTotalCount());
        assertEquals(3, summary.getPassCount());
        assertEquals(0, summary.getFailCount());
        assertEquals(85.17, summary.getAverage(), 0.0001);            // 255.5 / 3
        assertEquals(85.15, summary.getWeightedAverage(), 0.0001);   // 979.25 / 11.5
        assertEquals(100.00, summary.getPassRate(), 0.0001);
        assertEquals(0, new BigDecimal("11.5").compareTo(summary.getEarnedCredits()));
        assertEquals("11.5", summary.getEarnedCreditsText());
    }

    @Test
    @DisplayName("学生个人汇总：无成绩时各项为 0，不出现除零异常")
    void summarizeStudentEmpty() {
        User user = new User();
        user.setId(9L);
        user.setUsername("20239999");
        user.setRealName("新同学");
        StudentSummary summary = service.summarizeStudent(user, new ArrayList<Score>());
        assertEquals(0, summary.getTotalCount());
        assertEquals(0.0, summary.getAverage(), 0.0001);
        assertEquals(0.0, summary.getWeightedAverage(), 0.0001);
        assertEquals(0.0, summary.getPassRate(), 0.0001);
        assertEquals("0", summary.getEarnedCreditsText());
    }

    // ---------- 分数校验 ----------

    @Test
    @DisplayName("分数校验：合法值统一保留两位小数")
    void parseScoreValid() {
        assertEquals(new BigDecimal("0.00"), ScoreService.parseScore("0"));
        assertEquals(new BigDecimal("100.00"), ScoreService.parseScore(" 100 "));
        assertEquals(new BigDecimal("88.50"), ScoreService.parseScore("88.5"));
        assertEquals(new BigDecimal("59.99"), ScoreService.parseScore("59.99"));
    }

    @Test
    @DisplayName("分数校验：空、非数字、越界、超过两位小数均抛出中文提示")
    void parseScoreInvalid() {
        assertScoreError("分数不能为空", "");
        assertScoreError("分数不能为空", "   ");
        assertScoreError("分数格式不正确", "abc");
        assertScoreError("分数格式不正确", "88.555");
        assertScoreError("分数格式不正确", "1e2");
        assertScoreError("分数必须在 0 ~ 100 之间", "-1");
        assertScoreError("分数必须在 0 ~ 100 之间", "100.01");
        assertScoreError("分数必须在 0 ~ 100 之间", "120");
    }

    // ---------- 日期、原因、id 校验 ----------

    @Test
    @DisplayName("日期校验：今天与历史日期通过，未来日期、非法格式、过早日期被拒")
    void parseExamDate() {
        assertEquals(LocalDate.now(), ScoreService.parseExamDate(LocalDate.now().toString()));
        assertEquals(LocalDate.of(2026, 11, 10), ScoreService.parseExamDate("2026-11-10"));
        assertDateError("考试日期不能晚于今天", LocalDate.now().plusDays(1).toString());
        assertDateError("考试日期格式不正确", "2026/11/10");
        assertDateError("考试日期格式不正确", "2026-13-01");
        assertDateError("考试日期不能早于 2000-01-01", "1999-12-31");
        assertDateError("考试日期不能为空", "");
    }

    @Test
    @DisplayName("原因校验：必填、去空格、不超过 200 字符")
    void checkReason() {
        assertEquals("录入错误更正", ScoreService.checkReason("  录入错误更正  ", "修改"));
        assertReasonError("修改原因不能为空", "   ", "修改");
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 201; i++) {
            longText.append('字');
        }
        assertReasonError("修改原因不能超过 200 个字符", longText.toString(), "修改");
        assertReasonError("作废原因不能为空", null, "作废");
    }

    @Test
    @DisplayName("id 校验：正整数通过，空、0、负数、非数字被拒")
    void parseId() {
        assertEquals(12L, ScoreService.parseId(" 12 ", "成绩"));
        assertIdError("成绩编号不合法", "0");
        assertIdError("成绩编号不合法", "-3");
        assertIdError("成绩编号不合法", "abc");
        assertIdError("成绩不能为空", "");
    }

    // ---------- 分页 ----------

    @Test
    @DisplayName("分页：切片正确，页码越界自动夹到合法范围")
    void paginate() {
        List<Score> all = new ArrayList<Score>();
        for (int i = 1; i <= 23; i++) {
            Score s = score(3, "20230001", "李小明", 1, "CS101", "Java程序设计", "4.0", "90", Score.STATUS_NORMAL);
            s.setId((long) i);
            all.add(s);
        }
        ScoreService.PageSlice<Score> p1 = service.paginate(all, 1, 10);
        assertEquals(10, p1.getItems().size());
        assertEquals(3, p1.getTotalPages());
        assertFalse(p1.isHasPrev());
        assertTrue(p1.isHasNext());
        assertEquals(Long.valueOf(1L), p1.getItems().get(0).getId());

        ScoreService.PageSlice<Score> p3 = service.paginate(all, 3, 10);
        assertEquals(3, p3.getItems().size());
        assertEquals(Long.valueOf(21L), p3.getItems().get(0).getId());
        assertFalse(p3.isHasNext());

        assertEquals(1, service.paginate(all, 0, 10).getPageNo());
        assertEquals(3, service.paginate(all, 99, 10).getPageNo());
        assertEquals(1, service.paginate(new ArrayList<Score>(), 5, 10).getPageNo());
    }

    // ---------- CSV 导出 ----------

    @Test
    @DisplayName("CSV 导出：带 BOM、中文表头、分数两位小数、作废状态可读")
    void exportCsv() {
        List<Score> rows = new ArrayList<Score>();
        rows.add(score(3, "20230001", "李小明", 1, "CS101", "Java程序设计", "4.0", "92", Score.STATUS_NORMAL));
        rows.add(score(5, "20230003", "赵小雨", 2, "CS102", "数据库原理", "3.5", "95.5", Score.STATUS_VOID));
        String csv = service.exportCsv(rows);
        assertNotNull(csv);
        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("序号,学号,姓名,班级,科目代码,科目名称,学分,成绩,考试日期,状态"));
        assertTrue(csv.contains("1,20230001,李小明,24软工一班,CS101,Java程序设计,4.0,92.00,2026-11-10,有效"));
        assertTrue(csv.contains("2,20230003,赵小雨,24软工一班,CS102,数据库原理,3.5,95.50,2026-11-10,已作废"));
    }

    // ---------- 辅助断言 ----------

    private void assertScoreError(String expectedPart, final String input) {
        BusinessException ex = assertThrows(BusinessException.class, () -> ScoreService.parseScore(input));
        assertTrue(ex.getMessage().contains(expectedPart),
                "期望提示包含 [" + expectedPart + "]，实际为 [" + ex.getMessage() + "]");
    }

    private void assertDateError(String expectedPart, final String input) {
        BusinessException ex = assertThrows(BusinessException.class, () -> ScoreService.parseExamDate(input));
        assertTrue(ex.getMessage().contains(expectedPart),
                "期望提示包含 [" + expectedPart + "]，实际为 [" + ex.getMessage() + "]");
    }

    private void assertReasonError(String expectedPart, final String input, final String action) {
        BusinessException ex = assertThrows(BusinessException.class, () -> ScoreService.checkReason(input, action));
        assertTrue(ex.getMessage().contains(expectedPart),
                "期望提示包含 [" + expectedPart + "]，实际为 [" + ex.getMessage() + "]");
    }

    private void assertIdError(String expectedPart, final String input) {
        BusinessException ex = assertThrows(BusinessException.class, () -> ScoreService.parseId(input, "成绩"));
        assertTrue(ex.getMessage().contains(expectedPart),
                "期望提示包含 [" + expectedPart + "]，实际为 [" + ex.getMessage() + "]");
    }
}