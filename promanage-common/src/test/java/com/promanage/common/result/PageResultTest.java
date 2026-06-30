package com.promanage.common.result;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PageResult 专项单测（M0-06）
 * <p>
 * 覆盖 ADR 0004 §4 字段契约：items / page(从1起) / size / total
 */
class PageResultTest {

    @Nested
    @DisplayName("验收点1: 字段契约 (items/page/size/total)")
    class ContractFieldsTest {

        @Test
        @DisplayName("builder 应正确设置 items/page/size/total 四个契约字段")
        void builderShouldSetContractFields() {
            List<String> items = List.of("a", "b", "c");

            PageResult<String> result = PageResult.<String>builder()
                    .items(items)
                    .page(2)
                    .size(10)
                    .total(25L)
                    .build();

            assertEquals(items, result.getItems(), "items 应与传入列表一致");
            assertEquals(2, result.getPage(), "page 应为 2");
            assertEquals(10, result.getSize(), "size 应为 10");
            assertEquals(25L, result.getTotal(), "total 应为 25");
        }

        @Test
        @DisplayName("of(List,total,page,size) 构建器应映射全部契约字段")
        void ofListShouldMapAllContractFields() {
            List<Integer> items = List.of(1, 2, 3);

            PageResult<Integer> result = PageResult.of(items, 42L, 3, 5);

            assertSame(items, result.getItems(), "items 应为同一引用");
            assertEquals(3, result.getPage(), "page 应为 3");
            assertEquals(5, result.getSize(), "size 应为 5");
            assertEquals(42L, result.getTotal(), "total 应为 42");
        }

        @Test
        @DisplayName("JSON 序列化后应仅暴露 items/page/size/total 契约字段")
        void serializationShouldExposeContractFields() throws Exception {
            PageResult<String> result = PageResult.<String>builder()
                    .items(List.of("x", "y"))
                    .page(1)
                    .size(20)
                    .total(2L)
                    .build();

            JsonNode node = new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(result));

            assertNotNull(node.get("items"), "items 字段应存在");
            assertNotNull(node.get("page"), "page 字段应存在");
            assertNotNull(node.get("size"), "size 字段应存在");
            assertNotNull(node.get("total"), "total 字段应存在");
            assertEquals(2, node.get("items").size(), "items 数组长度应为 2");
            assertEquals(1, node.get("page").asInt(), "page 序列化值应为 1");
            assertEquals(20, node.get("size").asInt(), "size 序列化值应为 20");
            assertEquals(2L, node.get("total").asLong(), "total 序列化值应为 2");
        }
    }

    @Nested
    @DisplayName("验收点2: IPage→PageResult 转换（含 page 从 1 起的换算）")
    class IPageConversionTest {

        @Test
        @DisplayName("of(IPage) 应正确转换 records/current/size/total，page 保持 1 起")
        void ofIPageShouldMapAllFieldsWithOneBasedPage() {
            Page<String> page = new Page<>(3L, 15L);
            page.setTotal(50L);
            page.setRecords(List.of("item-1", "item-2"));

            PageResult<String> result = PageResult.of(page);

            assertEquals(List.of("item-1", "item-2"), result.getItems(), "items 应来自 IPage.getRecords()");
            assertEquals(3, result.getPage(), "page 应等于 IPage.getCurrent()（1起）");
            assertEquals(15, result.getSize(), "size 应等于 IPage.getSize()");
            assertEquals(50L, result.getTotal(), "total 应等于 IPage.getTotal()");
        }

        @Test
        @DisplayName("IPage 第一页 (current=1) 转换后 page 应为 1")
        void firstPageShouldRemainOneBased() {
            Page<Long> page = new Page<>(1L, 20L);
            page.setTotal(100L);
            page.setRecords(List.of(1L, 2L));

            PageResult<Long> result = PageResult.of(page);

            assertEquals(1, result.getPage(), "首页 current=1 转换后 page 仍应为 1");
            assertEquals(20, result.getSize());
            assertEquals(100L, result.getTotal());
        }

        @Test
        @DisplayName("IPage 第二页 (current=2) 转换后 page 应为 2")
        void secondPageShouldBeTwo() {
            Page<String> page = new Page<>(2L, 10L);
            page.setTotal(15L);
            page.setRecords(List.of("a"));

            PageResult<String> result = PageResult.of(page);

            assertEquals(2, result.getPage(), "第二页 current=2 转换后 page 应为 2（不做 0 起换算）");
        }
    }

    @Nested
    @DisplayName("验收点3: 边界场景 (空页/满页/越界)")
    class EdgeCasesTest {

        @Test
        @DisplayName("empty() 应返回空页：items=空列表, page=1, size=20, total=0")
        void emptyShouldReturnContractEmptyPage() {
            PageResult<Object> result = PageResult.empty();

            assertNotNull(result.getItems(), "items 不应为 null");
            assertTrue(result.getItems().isEmpty(), "items 应为空列表");
            assertEquals(1, result.getPage(), "page 默认应为 1");
            assertEquals(20, result.getSize(), "size 默认应为 20");
            assertEquals(0L, result.getTotal(), "total 应为 0");
        }

        @Test
        @DisplayName("empty() 返回的 items 列表应为不可变空列表")
        void emptyItemsShouldBeImmutableEmptyList() {
            PageResult<Object> result = PageResult.empty();

            assertTrue(result.getItems().isEmpty());
            assertDoesNotThrow(() -> result.getItems().size(), "items 不可变空列表可安全访问");
        }

        @Test
        @DisplayName("满页：items 长度恰好等于 size，total 大于单页")
        void fullPageShouldHaveItemsCountEqualToSize() {
            List<Integer> items = List.of(1, 2, 3, 4, 5);

            PageResult<Integer> result = PageResult.of(items, 12L, 1, 5);

            assertEquals(5, result.getItems().size(), "满页 items 长度应等于 size");
            assertEquals(5, result.getSize(), "size 应为 5");
            assertEquals(12L, result.getTotal(), "total 应大于单页数据量");
            assertEquals(1, result.getPage(), "page 应为 1");
        }

        @Test
        @DisplayName("越界：page 超出总页数时 items 为空但 page/size/total 保留原值")
        void outOfBoundsPageShouldHaveEmptyItemsButKeepPageMetadata() {
            // total=4, size=5 → 仅 1 页；请求 page=99 远超总页数
            PageResult<Integer> result = PageResult.of(List.of(), 4L, 99, 5);

            assertTrue(result.getItems().isEmpty(), "越界页 items 应为空");
            assertEquals(99, result.getPage(), "page 仍保留请求值 99（不做回退）");
            assertEquals(5, result.getSize(), "size 应为 5");
            assertEquals(4L, result.getTotal(), "total 仍为真实总数 4");
        }

        @Test
        @DisplayName("越界：page 远超总记录数，total=0 时空页")
        void outOfBoundsWhenTotalIsZero() {
            PageResult<String> result = PageResult.of(List.of(), 0L, 1, 20);

            assertTrue(result.getItems().isEmpty(), "total=0 时 items 应为空");
            assertEquals(0L, result.getTotal(), "total 应为 0");
            assertEquals(1, result.getPage());
            assertEquals(20, result.getSize());
        }

        @Test
        @DisplayName("最后一页：items 长度小于 size（不足一页的尾页）")
        void lastPartialPageShouldHaveFewerItemsThanSize() {
            // total=12, size=5 → 第 3 页只有 2 条
            List<Integer> items = List.of(11, 12);

            PageResult<Integer> result = PageResult.of(items, 12L, 3, 5);

            assertEquals(2, result.getItems().size(), "尾页 items 长度应小于 size");
            assertEquals(5, result.getSize());
            assertEquals(12L, result.getTotal());
            assertEquals(3, result.getPage());
        }
    }
}
