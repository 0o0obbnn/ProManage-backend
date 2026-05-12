package com.promanage.service.service;

import com.promanage.service.entity.DocumentAttachment;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 文档附件服务接口
 * <p>
 * 封装文档附件的数据访问与业务逻辑，避免 Controller 直接操作 Mapper。
 * </p>
 */
public interface IDocumentAttachmentService {

    /**
     * 查询指定文档的未删除附件列表
     *
     * @param documentId 文档ID
     * @return 附件列表
     */
    List<DocumentAttachment> listAttachments(Long documentId);

    /**
     * 上传附件：校验文件、净化文件名、持久化记录
     *
     * @param documentId 文档ID
     * @param file       上传的文件
     * @param uploaderId 上传人ID
     * @return 持久化后的附件实体
     */
    DocumentAttachment uploadAttachment(Long documentId, MultipartFile file, Long uploaderId);
}
