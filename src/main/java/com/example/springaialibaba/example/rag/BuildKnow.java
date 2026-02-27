package com.example.springaialibaba.example.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import java.util.List;


/**
 * @author Gabriel
 * @version 1.0
 * @date 2026/2/24 14:29
 * @description: TODO
 */
public class BuildKnow {
    private VectorStore vectorStore;

    public void main(String[] args) {
        // 1. 加载文档
        Resource resource = new FileSystemResource("path/to/document.txt");
        TextReader textReader = new TextReader(resource);
        List<Document> documents = textReader.get();

        // 2. 分割文档为块
        TokenTextSplitter splitter = new TokenTextSplitter();
        List<Document> chunks = splitter.apply(documents);

        // 3. 将块添加到向量存储
        vectorStore.add(chunks);

        // 现在你可以使用向量存储进行检索
        List<Document> results = vectorStore.similaritySearch("查询文本");
    }
}
