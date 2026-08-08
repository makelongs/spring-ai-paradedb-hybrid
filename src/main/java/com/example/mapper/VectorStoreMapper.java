package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.domain.dto.FtsHit;
import com.example.domain.entity.VectorStoreEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface VectorStoreMapper extends BaseMapper<VectorStoreEntity> {

    @Select("""
            SELECT id, content, metadata, pdb.score(id) AS bm25_score
            FROM public.vector_store
            WHERE content ||| #{query}
            ORDER BY bm25_score DESC
            LIMIT #{limit}
            """)
    List<FtsHit> searchByBm25(@Param("query") String query,
                              @Param("limit") int limit);

    @Select("""
            SELECT COUNT(*)
            FROM public.vector_store
            """)
    Long selectCount();
}
