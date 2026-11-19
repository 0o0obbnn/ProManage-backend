package com.promanage.common.result;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 统一分页响应类型（ADR 0004 §4）
 * <p>
 * 字段契约：items / page(从1起) / size / total
 * </p>
 *
 * @param <T> 数据类型
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "分页结果")
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PageResult<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 数据列表
     */
    @Schema(description = "数据列表")
    private List<T> items;

    /**
     * 当前页码（从 1 起）
     */
    @Schema(description = "当前页码", example = "1")
    private Integer page;

    /**
     * 每页记录数
     */
    @Schema(description = "每页记录数", example = "20")
    private Integer size;

    /**
     * 总记录数
     */
    @Schema(description = "总记录数", example = "100")
    private Long total;

    /**
     * 从 MyBatis-Plus IPage 转换（page 从 1 起）
     *
     * @param iPage MyBatis-Plus 分页结果
     * @param <T>   数据类型
     * @return PageResult
     */
    public static <T> PageResult<T> of(final IPage<T> iPage) {
        return PageResult.<T>builder()
                .items(iPage.getRecords())
                .page((int) iPage.getCurrent())
                .size((int) iPage.getSize())
                .total(iPage.getTotal())
                .build();
    }

    /**
     * 从列表和分页参数构建
     *
     * @param items  数据列表
     * @param total  总记录数
     * @param page   当前页码（从 1 起）
     * @param size   每页记录数
     * @param <T>    数据类型
     * @return PageResult
     */
    public static <T> PageResult<T> of(final List<T> items, final long total, final int page, final int size) {
        return PageResult.<T>builder()
                .items(items)
                .page(page)
                .size(size)
                .total(total)
                .build();
    }

    /**
     * 空分页结果
     *
     * @param <T> 数据类型
     * @return PageResult
     */
    public static <T> PageResult<T> empty() {
        return PageResult.<T>builder()
                .items(List.of())
                .page(1)
                .size(20)
                .total(0L)
                .build();
    }

    // ========== 向后兼容方法（M2-08 迁移后删除） ==========

    /** @deprecated 使用 {@link #getItems()} */
    @Deprecated
    public List<T> getList() { return items; }

    /** @deprecated 使用 {@link #getSize()} */
    @Deprecated
    public Integer getPageSize() { return size; }

    /** @deprecated 不属于契约字段，移除 */
    @Deprecated
    public Integer getTotalPages() {
        return (size == null || size == 0 || total == null) ? 0 : (int) Math.ceilDiv(total, size);
    }

    /** @deprecated 不属于契约字段，移除 */
    @Deprecated
    public Boolean getHasNext() {
        final int tp = getTotalPages();
        return page != null && page < tp;
    }

    /** @deprecated 不属于契约字段，移除 */
    @Deprecated
    public Boolean getHasPrevious() {
        return page != null && page > 1;
    }
}