package com.hsp.common.dto;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

/**
 * 分页查询参数
 */
@Data
public class PageParam {

    private Integer page = 1;
    private Integer size = 10;

    /** 页码（最小 1） */
    public int pageNo() {
        return page == null || page < 1 ? 1 : page;
    }

    /** 每页条数（1-200） */
    public int pageSize() {
        return size == null || size < 1 ? 10 : Math.min(size, 200);
    }

    /** 转换为 MyBatis-Plus 分页对象 */
    public <T> Page<T> mpPage() {
        return new Page<>(pageNo(), pageSize());
    }
}
