package com.example.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("public.vector_store")
public class VectorStoreEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String content;

    @TableField("metadata")
    private String metadata;
}
