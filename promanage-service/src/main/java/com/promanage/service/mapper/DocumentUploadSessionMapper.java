package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.DocumentUploadSession;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 文档上传会话 Mapper（M1-06，对齐 V2.0.14 列名）
 */
@Mapper
public interface DocumentUploadSessionMapper extends BaseMapper<DocumentUploadSession> {

    @Select("SELECT * FROM tb_document_upload_session WHERE upload_id = #{uploadId} AND deleted = FALSE")
    DocumentUploadSession findByUploadId(@Param("uploadId") String uploadId);

    @Delete("DELETE FROM tb_document_upload_session WHERE upload_id = #{uploadId}")
    int deleteByUploadId(@Param("uploadId") String uploadId);
}
