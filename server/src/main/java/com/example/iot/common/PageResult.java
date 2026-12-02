package com.example.iot.common;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

import java.util.List;

/**
 * 分页结果封装。与 MyBatis-Plus 的 Page 互转，前端拿到的是 { list, total, page, size }。
 */
@Data
public class PageResult<T> {
    private List<T> list;
    private long total;
    private long page;
    private long size;
    public static <T> PageResult<T> of(Page<T> page){
        PageResult<T> pageResult = new PageResult<>();
        pageResult.setTotal(page.getTotal());
        pageResult.setList(page.getRecords());
        pageResult.setPage(page.getCurrent());
        pageResult.setSize(page.getSize());
        return pageResult;
     }
}
