package com.silviastudio.peoplehub.common.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** 通用分页参数，page 从 1 开始。 */
public class PageQuery {

    @Min(1)
    private long page = 1;

    @Min(1)
    @Max(500)
    private long size = 20;

    public long getPage() {
        return page;
    }

    public void setPage(long page) {
        this.page = page;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }

    public <T> com.baomidou.mybatisplus.extension.plugins.pagination.Page<T> toPage() {
        return new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size);
    }
}
