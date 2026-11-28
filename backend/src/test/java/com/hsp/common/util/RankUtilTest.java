package com.hsp.common.util;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 排名计算测试：竞赛排名法，同分同名次 */
class RankUtilTest {

    @Test
    void shouldRankFromHighToLow() {
        Map<Long, Number> scores = new HashMap<>();
        scores.put(1L, 95);
        scores.put(2L, 88);
        scores.put(3L, 100);
        Map<Long, Integer> rank = RankUtil.rank(scores);
        assertEquals(1, rank.get(3L));
        assertEquals(2, rank.get(1L));
        assertEquals(3, rank.get(2L));
    }

    @Test
    void tiedScoresShouldShareRankAndSkipNext() {
        // 100, 100, 90, 80 → 1, 1, 3, 4
        Map<Long, Number> scores = new HashMap<>();
        scores.put(1L, 100);
        scores.put(2L, 100);
        scores.put(3L, 90);
        scores.put(4L, 80);
        Map<Long, Integer> rank = RankUtil.rank(scores);
        assertEquals(1, rank.get(1L));
        assertEquals(1, rank.get(2L));
        assertEquals(3, rank.get(3L));
        assertEquals(4, rank.get(4L));
    }

    @Test
    void decimalScoresShouldCompareCorrectly() {
        Map<String, Number> scores = new HashMap<>();
        scores.put("a", 88.5);
        scores.put("b", 88.0);
        scores.put("c", 87.5);
        Map<String, Integer> rank = RankUtil.rank(scores);
        assertEquals(1, rank.get("a"));
        assertEquals(2, rank.get("b"));
        assertEquals(3, rank.get("c"));
    }

    @Test
    void emptyInputShouldReturnEmpty() {
        assertEquals(0, RankUtil.rank(new HashMap<>()).size());
    }
}
