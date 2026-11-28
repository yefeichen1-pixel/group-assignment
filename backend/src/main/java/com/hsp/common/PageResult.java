package com.hsp.common;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.Data;

import java.util.List;

/**
 * 分页结果
 */
@Data
public class PageResult<T> {

    /** 总记录数 */
    private long total;
    /** 当前页码 */
    private long page;
    /** 每页条数 */
    private long size;
    /** 当前页数据 */
    private List<T> list;

    public static <T> PageResult<T> of(IPage<T> p) {
        return of(p.getTotal(), p.getCurrent(), p.getSize(), p.getRecords());
    }

    public static <T> PageResult<T> of(long total, long page, long size, List<T> list) {
        PageResult<T> r = new PageResult<>();
        r.setTotal(total);
        r.setPage(page);
        r.setSize(size);
        r.setList(list);
        return r;
    }
}
