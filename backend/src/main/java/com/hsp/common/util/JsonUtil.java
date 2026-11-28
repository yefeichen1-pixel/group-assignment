package com.hsp.common.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hsp.common.BusinessException;
import com.hsp.common.model.Attachment;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * JSON 工具类
 */
public final class JsonUtil {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .findAndRegisterModules();

    private static final TypeReference<List<Attachment>> ATTACHMENT_LIST = new TypeReference<>() {
    };

    private JsonUtil() {
    }

    public static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new BusinessException("数据序列化失败");
        }
    }

    /** 将 JSON 数组字符串解析为 List */
    public static <T> List<T> toList(String json, TypeReference<List<T>> type) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            List<T> list = MAPPER.readValue(json, type);
            return list == null ? new ArrayList<>() : list;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public static List<Attachment> toAttachments(String json) {
        return toList(json, ATTACHMENT_LIST);
    }

    /** 附件列表转 JSON 字符串（空列表返回 null） */
    public static String fromAttachments(List<Attachment> list) {
        return (list == null || list.isEmpty()) ? null : toJson(list);
    }
}
