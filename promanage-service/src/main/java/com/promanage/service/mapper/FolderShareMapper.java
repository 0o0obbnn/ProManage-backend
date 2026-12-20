package com.promanage.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.promanage.service.entity.FolderShare;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface FolderShareMapper extends BaseMapper<FolderShare> {

    List<FolderShare> findByFolderId(@Param("folderId") Long folderId);

    List<FolderShare> findBySharedWithUserId(@Param("userId") Long userId);

    FolderShare findByShareToken(@Param("shareToken") String shareToken);
}
