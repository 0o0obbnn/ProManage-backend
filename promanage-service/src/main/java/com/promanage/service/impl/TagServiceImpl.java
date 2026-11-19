package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.DocumentTag;
import com.promanage.service.entity.Tag;
import com.promanage.service.mapper.DocumentTagMapper;
import com.promanage.service.mapper.TagMapper;
import com.promanage.service.ITagService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TagServiceImpl implements ITagService {

    private final TagMapper tagMapper;
    private final DocumentTagMapper documentTagMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTag(final Tag tag) {
        if (tag == null || StringUtils.isBlank(tag.getName())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "标签名称不能为空");
        }
        final Tag existing = tagMapper.findByName(tag.getName(), null);
        if (existing != null) {
            return existing.getId();
        }
        tag.setCreateTime(LocalDateTime.now());
        tag.setUpdateTime(LocalDateTime.now());
        tag.setDeleted(false);
        tagMapper.insert(tag);
        return tag.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTag(final Long id, final Tag tag) {
        if (id == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "标签ID不能为空");
        }
        final Tag toUpdate = new Tag();
        toUpdate.setId(id);
        toUpdate.setName(tag.getName());
        toUpdate.setColor(tag.getColor());
        toUpdate.setUpdateTime(LocalDateTime.now());
        tagMapper.updateById(toUpdate);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTag(final Long tagId) {
        if (tagId == null) {
            return;
        }
        final Tag tag = new Tag();
        tag.setId(tagId);
        tag.setDeleted(true);
        tag.setUpdateTime(LocalDateTime.now());
        tagMapper.updateById(tag);
    }

    @Override
    public Tag getTagById(final Long tagId) {
        return tagId == null ? null : tagMapper.selectById(tagId);
    }

    @Override
    public List<Tag> getTagsByProjectId(final Long projectId) {
        return tagMapper.findByProjectId(projectId);
    }

    @Override
    public List<Tag> getTagsByDocumentId(final Long documentId) {
        if (documentId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID不能为空");
        }
        return tagMapper.findByDocumentId(documentId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Tag getTagByName(final String name, final Long projectId) {
        if (StringUtils.isBlank(name)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "标签名称不能为空");
        }
        return tagMapper.findByName(name, projectId);
    }

    @Override
    public List<Tag> getPopularTags(final Long projectId, final Integer limit) {
        return tagMapper.findPopularTags(projectId, (limit == null || limit <= 0) ? 10 : limit);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addTagsToDocument(final Long documentId, final List<Long> tagIds) {
        if (documentId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID不能为空");
        }
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        for (final Long tagId : tagIds) {
            if (tagId == null) {
                continue;
            }
            final int count = documentTagMapper.countByDocumentIdAndTagId(documentId, tagId);
            if (count > 0) {
                continue;
            }
            final DocumentTag dt = new DocumentTag();
            dt.setDocumentId(documentId);
            dt.setTagId(tagId);
            dt.setCreatedAt(LocalDateTime.now());
            documentTagMapper.insert(dt);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeTagsFromDocument(final Long documentId, final List<Long> tagIds) {
        if (documentId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID不能为空");
        }
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        for (final Long tagId : tagIds) {
            final LambdaQueryWrapper<DocumentTag> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(DocumentTag::getDocumentId, documentId);
            wrapper.eq(DocumentTag::getTagId, tagId);
            documentTagMapper.delete(wrapper);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDocumentTags(final Long documentId, final List<Long> tagIds) {
        if (documentId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文档ID不能为空");
        }
        final List<Long> current = documentTagMapper.findTagIdsByDocumentId(documentId);
        final List<Long> toAdd = new java.util.ArrayList<>();
        final List<Long> toRemove = new java.util.ArrayList<>();
        if (tagIds != null) {
            for (final Long id : tagIds) {
                if (current == null || !current.contains(id)) {
                    toAdd.add(id);
                }
            }
        }
        if (current != null) {
            for (final Long id : current) {
                if (tagIds == null || !tagIds.contains(id)) {
                    toRemove.add(id);
                }
            }
        }
        if (!toAdd.isEmpty()) {
            addTagsToDocument(documentId, toAdd);
        }
        if (!toRemove.isEmpty()) {
            removeTagsFromDocument(documentId, toRemove);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Tag getOrCreateTag(final String name, final Long projectId, Long creatorId) {
        if (StringUtils.isBlank(name)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "标签名称不能为空");
        }
        final Tag existing = tagMapper.findByName(name, projectId);
        if (existing != null) {
            return existing;
        }
        final Tag tag = new Tag();
        tag.setName(name.trim());
        tag.setCreateTime(LocalDateTime.now());
        tag.setUpdateTime(LocalDateTime.now());
        tag.setDeleted(false);
        tagMapper.insert(tag);
        return tag;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Tag> ensureTagsExist(final List<String> tagNames) {
        final List<Tag> result = new ArrayList<>();
        if (tagNames == null || tagNames.isEmpty()) {
            return result;
        }
        for (final String name : tagNames) {
            if (StringUtils.isBlank(name)) {
                continue;
            }
            final Tag existing = tagMapper.findByName(name, null);
            if (existing != null) {
                result.add(existing);
            } else {
                final Tag tag = new Tag();
                tag.setName(name.trim());
                tag.setDeleted(false);
                tag.setCreateTime(LocalDateTime.now());
                tag.setUpdateTime(LocalDateTime.now());
                tagMapper.insert(tag);
                result.add(tag);
            }
        }
        return result;
    }
}


