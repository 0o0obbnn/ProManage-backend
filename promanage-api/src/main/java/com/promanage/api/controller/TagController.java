package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.api.dto.response.TagResponse;
import com.promanage.service.entity.Tag;
import com.promanage.service.ITagService;
import com.promanage.api.mapper.TagDtoMapper;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/tags")
@RequiredArgsConstructor
@io.swagger.v3.oas.annotations.tags.Tag(name = "标签管理", description = "标签管理相关接口")
public class TagController {

    private final ITagService tagService;
    private final TagDtoMapper tagDtoMapper;

    @PostMapping
    @Operation(summary = "创建标签")
    @PreAuthorize("hasAuthority('tag:manage')")
    public Result<Long> create(@RequestBody final Tag tag) {
        final Long id = tagService.createTag(tag);
        return Result.success(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新标签")
    @PreAuthorize("hasAuthority('tag:manage')")
    public Result<Void> update(@PathVariable final Long id, @RequestBody final Tag tag) {
        tagService.updateTag(id, tag);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除标签")
    @PreAuthorize("hasAuthority('tag:manage')")
    public Result<Void> delete(@PathVariable final Long id) {
        tagService.deleteTag(id);
        return Result.success();
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取标签详情")
    @PreAuthorize("hasAuthority('tag:view')")
    public Result<TagResponse> getById(@PathVariable final Long id) {
        final Tag tag = tagService.getTagById(id);
        return Result.success(tagDtoMapper.toDto(tag));
    }

    @GetMapping
    @Operation(summary = "标签列表/查询")
    @PreAuthorize("hasAuthority('tag:view')")
    public Result<List<TagResponse>> list(@RequestParam(required = false) final String name,
                                  @RequestParam(required = false) final Long projectId,
                                  @RequestParam(required = false, defaultValue = "100") final Integer limit) {
        if (name != null && !name.isBlank()) {
            final Tag tag = tagService.getTagByName(name, projectId);
            return Result.success(tag == null ? List.of() : List.of(tagDtoMapper.toDto(tag)));
        }
        final int effectiveLimit = (limit == null || limit <= 0) ? 100 : limit;
        final List<Tag> tags = tagService.getPopularTags(projectId, effectiveLimit);
        return Result.success(tagDtoMapper.toDtoList(tags));
    }
}


