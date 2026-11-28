package com.hsp.modules.score.service;

import com.hsp.config.AppProperties;
import com.hsp.modules.leave.service.LeaveService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 业务规则测试：成绩取值范围、请假时长展示、学校二级审批阈值 */
class BusinessRuleTest {

    private static final BigDecimal FULL = new BigDecimal("150");

    @Test
    void scoreShouldBeWithinZeroAndFullScore() {
        assertTrue(ScoreService.inRange(new BigDecimal("0"), FULL));
        assertTrue(ScoreService.inRange(new BigDecimal("88.5"), FULL));
        assertTrue(ScoreService.inRange(new BigDecimal("150"), FULL));
        assertFalse(ScoreService.inRange(new BigDecimal("-1"), FULL));
        assertFalse(ScoreService.inRange(new BigDecimal("150.5"), FULL));
    }

    @Test
    void durationTextShouldCombineDaysAndHours() {
        assertEquals("10小时", LeaveService.durationText(new BigDecimal("10.0")));
        assertEquals("5.5小时", LeaveService.durationText(new BigDecimal("5.5")));
        assertEquals("2天10小时", LeaveService.durationText(new BigDecimal("58.0")));
        assertEquals("3天", LeaveService.durationText(new BigDecimal("72.0")));
        assertEquals("", LeaveService.durationText(null));
    }

    @Test
    void leaveOver72HoursShouldNeedSchoolApproval() {
        long threshold = new AppProperties().getLeaveSchoolThresholdHours();
        assertEquals(72, threshold);
        assertTrue(new BigDecimal("73.0").compareTo(BigDecimal.valueOf(threshold)) > 0);
        assertFalse(new BigDecimal("72.0").compareTo(BigDecimal.valueOf(threshold)) > 0);
    }
}
