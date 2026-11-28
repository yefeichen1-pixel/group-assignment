package com.hsp.common.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 排名计算工具：竞赛排名法，相同分数名次相同，如 1、2、2、4。
 */
public final class RankUtil {

    private RankUtil() {
    }

    /**
     * @param values key → 分数
     * @return key → 名次（分数从高到低）
     */
    public static <K> Map<K, Integer> rank(Map<K, ? extends Number> values) {
        List<Map.Entry<K, ? extends Number>> sorted = new ArrayList<>(values.entrySet());
        sorted.sort((a, b) -> Double.compare(b.getValue().doubleValue(), a.getValue().doubleValue()));
        Map<K, Integer> result = new HashMap<>();
        double last = Double.NaN;
        int lastRank = 0;
        for (int i = 0; i < sorted.size(); i++) {
            double value = sorted.get(i).getValue().doubleValue();
            if (Double.isNaN(last) || value != last) {
                lastRank = i + 1;
            }
            result.put(sorted.get(i).getKey(), lastRank);
            last = value;
        }
        return result;
    }
}
