package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IProjectService;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.Project;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.service.IPermissionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class DocumentPermissionServiceTest {

    @Mock
    private IProjectService projectService;

    @Mock
    private IPermissionService permissionService;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private DocumentPermissionService documentPermissionService;

    @Test
    void shouldReturnDocument_whenDocumentExistsAndUserHasProjectAccess() {
        Long documentId = 1L;
        Long projectId = 10L;
        Long userId = 100L;

        Document document = new Document();
        document.setId(documentId);
        document.setProjectId(projectId);
        Project project = new Project();
        project.setId(projectId);

        given(documentMapper.selectById(documentId)).willReturn(document);
        given(projectService.getById(projectId)).willReturn(project);
        given(permissionService.isProjectMember(userId, projectId)).willReturn(true);

        assertThatCode(() -> documentPermissionService.validateDocumentAccess(documentId, userId))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldThrowNotFoundException_whenDocumentNotFound() {
        Long documentId = 2L;
        Long userId = 100L;

        given(documentMapper.selectById(documentId)).willReturn(null);

        assertThatThrownBy(() -> documentPermissionService.validateDocumentAccess(documentId, userId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ResultCode.NOT_FOUND.getCode());
    }

    @Test
    void shouldThrowForbiddenException_whenUserHasNoProjectAccess() {
        Long documentId = 3L;
        Long projectId = 20L;
        Long userId = 200L;

        Document document = new Document();
        document.setId(documentId);
        document.setProjectId(projectId);
        Project project = new Project();
        project.setId(projectId);

        given(documentMapper.selectById(documentId)).willReturn(document);
        given(projectService.getById(projectId)).willReturn(project);
        given(permissionService.isProjectMember(userId, projectId)).willReturn(false);

        assertThatThrownBy(() -> documentPermissionService.validateDocumentAccess(documentId, userId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ResultCode.FORBIDDEN.getCode());
    }
}
