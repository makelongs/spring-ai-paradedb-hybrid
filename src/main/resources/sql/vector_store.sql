DROP TABLE IF EXISTS public.vector_store;

CREATE TABLE "public"."vector_store"
(
    "id"        varchar(255) COLLATE "pg_catalog"."default" NOT NULL,
    "content"   text COLLATE "pg_catalog"."default",
    "metadata"  jsonb,
    "embedding" vector(1024)
);


CREATE INDEX idx_vector_store_embedding
    ON public.vector_store
    USING hnsw (embedding vector_cosine_ops);

CREATE INDEX idx_vector_store_bm25
    ON public.vector_store
    USING bm25 (id, content, metadata)
    WITH (key_field='id', text_fields='{"content": {"tokenizer": {"type": "jieba"}}}', json_fields = '{"metadata": {"tokenizer": {"type": "jieba"},"fast": true}}');

ALTER TABLE "public"."vector_store"
ADD CONSTRAINT "vector_store_pkey" PRIMARY KEY ("id");
