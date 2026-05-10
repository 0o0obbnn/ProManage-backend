package com.promanage.service.impl;

import com.promanage.service.service.impl.TagServiceImpl;

import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.DocumentTag;
import com.promanage.service.entity.Tag;
import com.promanage.service.mapper.DocumentTagMapper;
import com.promanage.service.mapper.TagMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TagServiceImpl 单元测试")
class TagServiceImplTest {

    @Mock
    private TagMapper tagMapper;

    @Mock
    private DocumentTagMapper documentTagMapper;

    @InjectMocks
    private TagServiceImpl tagService;

    private Tag testTag;
    private static final Long TAG_ID = 1L;
    private static final Long PROJECT_ID = 10L;
    private static final Long USER_ID = 100L;

    @BeforeEach
    void setUp() {
        testTag = new Tag();
        testTag.setId(TAG_ID);
        testTag.setName("重要");
        testTag.setColor("#FF0000");
        testTag.setProjectId(PROJECT_ID);
        testTag.setDeleted(false);
    }

    @Test
    @DisplayName("should create new tag successfully")
    void shouldCreateTag_whenNameNotExists() {
        when(tagMapper.findByName("重要", null)).thenReturn(null);
        when(tagMapper.insert(Mockito.<Tag>any())).thenReturn(1);

        Long result = tagService.createTag(testTag);

        assertThat(result).isEqualTo(TAG_ID);
        verify(tagMapper).insert(Mockito.<Tag>any());
    }

    @Test
    @DisplayName("should return existing tag id when name exists")
    void shouldReturnExistingTag_whenNameAlreadyExists() {
        Tag existing = new Tag();
        existing.setId(2L);
        existing.setName("重要");
        when(tagMapper.findByName("重要", null)).thenReturn(existing);

        Long result = tagService.createTag(testTag);

        assertThat(result).isEqualTo(2L);
        verify(tagMapper, never()).insert(Mockito.<Tag>any());
    }

    @Test
    @DisplayName("should throw exception when tag name is blank")
    void shouldThrowException_whenTagNameIsBlank() {
        Tag tag = new Tag();
        tag.setName("");

        assertThatThrownBy(() -> tagService.createTag(tag))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("标签名称不能为空");
    }

    @Test
    @DisplayName("should update tag successfully")
    void shouldUpdateTag_whenValidDataProvided() {
        when(tagMapper.updateById(Mockito.<Tag>any())).thenReturn(1);

        Tag updateData = new Tag();
        updateData.setName("非常重要");
        updateData.setColor("#FF0000");
        tagService.updateTag(TAG_ID, updateData);

        verify(tagMapper).updateById(argThat((Tag tag) -> 
            tag.getId().equals(TAG_ID) && tag.getName().equals("非常重要")
        ));
    }

    @Test
    @DisplayName("should throw exception when update tag id is null")
    void shouldThrowException_whenUpdateTagIdIsNull() {
        assertThatThrownBy(() -> tagService.updateTag(null, testTag))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("标签ID不能为空");
    }

    @Test
    @DisplayName("should delete tag successfully")
    void shouldDeleteTag_whenValidIdProvided() {
        when(tagMapper.updateById(Mockito.<Tag>any())).thenReturn(1);

        tagService.deleteTag(TAG_ID);

        verify(tagMapper).updateById(argThat((Tag tag) -> 
            tag.getId().equals(TAG_ID) && tag.getDeleted() != null && tag.getDeleted()
        ));
    }

    @Test
    @DisplayName("should return null when delete tag with null id")
    void shouldReturnNull_whenDeleteTagWithNullId() {
        tagService.deleteTag(null);
        verify(tagMapper, never()).updateById(Mockito.<Tag>any());
    }

    @Test
    @DisplayName("should get tag by id successfully")
    void shouldGetTagById_whenTagExists() {
        when(tagMapper.selectById(TAG_ID)).thenReturn(testTag);

        Tag result = tagService.getTagById(TAG_ID);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(TAG_ID);
    }

    @Test
    @DisplayName("should return null when get tag with null id")
    void shouldReturnNull_whenGetTagWithNullId() {
        Tag result = tagService.getTagById(null);
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("should get tags by project id")
    void shouldGetTagsByProjectId_whenProjectIdProvided() {
        when(tagMapper.findByProjectId(PROJECT_ID)).thenReturn(Arrays.asList(testTag));

        List<Tag> result = tagService.getTagsByProjectId(PROJECT_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProjectId()).isEqualTo(PROJECT_ID);
    }

    @Test
    @DisplayName("should get tags by document id")
    void shouldGetTagsByDocumentId_whenDocumentIdProvided() {
        Long documentId = 50L;
        when(tagMapper.findByDocumentId(documentId)).thenReturn(Arrays.asList(testTag));

        List<Tag> result = tagService.getTagsByDocumentId(documentId);

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("should throw exception when document id is null")
    void shouldThrowException_whenDocumentIdIsNull() {
        assertThatThrownBy(() -> tagService.getTagsByDocumentId(null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文档ID不能为空");
    }

    @Test
    @DisplayName("should get tag by name")
    void shouldGetTagByName_whenNameProvided() {
        when(tagMapper.findByName("重要", PROJECT_ID)).thenReturn(testTag);

        Tag result = tagService.getTagByName("重要", PROJECT_ID);

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("重要");
    }

    @Test
    @DisplayName("should throw exception when tag name is blank")
    void shouldThrowException_whenGetTagByNameWithBlankName() {
        assertThatThrownBy(() -> tagService.getTagByName("", PROJECT_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("标签名称不能为空");
    }

    @Test
    @DisplayName("should get popular tags")
    void shouldGetPopularTags_whenLimitProvided() {
        when(tagMapper.findPopularTags(PROJECT_ID, 5)).thenReturn(Arrays.asList(testTag));

        List<Tag> result = tagService.getPopularTags(PROJECT_ID, 5);

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("should use default limit when limit is invalid")
    void shouldUseDefaultLimit_whenInvalidLimitProvided() {
        when(tagMapper.findPopularTags(PROJECT_ID, 10)).thenReturn(Arrays.asList(testTag));

        List<Tag> result = tagService.getPopularTags(PROJECT_ID, -1);

        assertThat(result).hasSize(1);
        verify(tagMapper).findPopularTags(PROJECT_ID, 10);
    }

    @Test
    @DisplayName("should add tags to document")
    void shouldAddTagsToDocument_whenValidDataProvided() {
        Long documentId = 50L;
        List<Long> tagIds = Arrays.asList(1L, 2L);
        when(documentTagMapper.countByDocumentIdAndTagId(documentId, 1L)).thenReturn(0);
        when(documentTagMapper.countByDocumentIdAndTagId(documentId, 2L)).thenReturn(0);
        when(documentTagMapper.insert((DocumentTag) any())).thenReturn(1);

        tagService.addTagsToDocument(documentId, tagIds);

        verify(documentTagMapper, times(2)).insert((DocumentTag) any());
    }

    @Test
    @DisplayName("should skip existing tags when adding to document")
    void shouldSkipExistingTags_whenAddingToDocument() {
        Long documentId = 50L;
        List<Long> tagIds = Arrays.asList(1L);
        when(documentTagMapper.countByDocumentIdAndTagId(documentId, 1L)).thenReturn(1);

        tagService.addTagsToDocument(documentId, tagIds);

        verify(documentTagMapper, never()).insert((DocumentTag) any());
    }

    @Test
    @DisplayName("should throw exception when document id is null")
    void shouldThrowException_whenAddTagsWithNullDocumentId() {
        assertThatThrownBy(() -> tagService.addTagsToDocument(null, Arrays.asList(1L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文档ID不能为空");
    }

    @Test
    @DisplayName("should return early when tag ids is empty")
    void shouldReturnEarly_whenTagIdsIsEmpty() {
        tagService.addTagsToDocument(50L, Collections.emptyList());
        verify(documentTagMapper, never()).insert(Mockito.<com.promanage.service.entity.DocumentTag>any());
    }

    @Test
    @DisplayName("should remove tags from document")
    void shouldRemoveTagsFromDocument_whenValidDataProvided() {
        Long documentId = 50L;
        List<Long> tagIds = Arrays.asList(1L, 2L);

        tagService.removeTagsFromDocument(documentId, tagIds);

        verify(documentTagMapper, times(2)).delete(any());
    }

    @Test
    @DisplayName("should return early when remove tags with empty list")
    void shouldReturnEarly_whenRemoveEmptyTagList() {
        tagService.removeTagsFromDocument(50L, Collections.emptyList());
        verify(documentTagMapper, never()).delete(any());
    }

    @Test
    @DisplayName("should update document tags")
    void shouldUpdateDocumentTags_whenValidDataProvided() {
        Long documentId = 50L;
        List<Long> newTagIds = Arrays.asList(2L, 3L);
        when(documentTagMapper.findTagIdsByDocumentId(documentId)).thenReturn(Arrays.asList(1L, 2L));
        when(documentTagMapper.countByDocumentIdAndTagId(documentId, 3L)).thenReturn(0);
        when(documentTagMapper.insert((DocumentTag) any())).thenReturn(1);

        tagService.updateDocumentTags(documentId, newTagIds);

        verify(documentTagMapper).insert((DocumentTag) any());
        verify(documentTagMapper).delete(any());
    }

    @Test
    @DisplayName("should get or create existing tag")
    void shouldGetExistingTag_whenNameExists() {
        when(tagMapper.findByName("重要", PROJECT_ID)).thenReturn(testTag);

        Tag result = tagService.getOrCreateTag("重要", PROJECT_ID, USER_ID);

        assertThat(result).isEqualTo(testTag);
        verify(tagMapper, never()).insert(Mockito.<Tag>any());
    }

    @Test
    @DisplayName("should create new tag when name not exists")
    void shouldCreateNewTag_whenNameNotExists() {
        when(tagMapper.findByName("新标签", PROJECT_ID)).thenReturn(null);
        when(tagMapper.insert(Mockito.<Tag>any())).thenReturn(1);

        Tag result = tagService.getOrCreateTag("新标签", PROJECT_ID, USER_ID);

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("新标签");
        verify(tagMapper).insert(Mockito.<Tag>any());
    }

    @Test
    @DisplayName("should ensure tags exist")
    void shouldEnsureTagsExist_whenTagNamesProvided() {
        List<String> tagNames = Arrays.asList("重要", "紧急");
        when(tagMapper.findByName("重要", null)).thenReturn(testTag);
        when(tagMapper.findByName("紧急", null)).thenReturn(null);
        when(tagMapper.insert(Mockito.<Tag>any())).thenReturn(1);

        List<Tag> result = tagService.ensureTagsExist(tagNames);

        assertThat(result).hasSize(2);
        verify(tagMapper).insert(Mockito.<Tag>any());
    }

    @Test
    @DisplayName("should return empty list when ensure tags with empty list")
    void shouldReturnEmptyList_whenEnsureTagsWithEmptyList() {
        List<Tag> result = tagService.ensureTagsExist(Collections.emptyList());
        assertThat(result).isEmpty();
    }
}
