package com.cm;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@SpringBootTest
public class RedisVectorStoreTest {

    @Autowired
    private VectorStore vectorStore;

    // ...
    @Test
    public void test() {
        // 创建带有唯一ID的文档，以便后续可以识别和删除
        List<Document> documents = List.of(
                new Document("d1", "我喜欢java", Map.of("topic", "programming_language", "language", "java")),
                new Document("d2", "我喜欢python", Map.of("topic", "programming_language", "language", "python")),
                new Document("d3", "我喜欢c++", Map.of("topic", "programming_language", "language", "c++")),
                new Document("d4", "我喜欢go", Map.of("topic", "programming_language", "language", "go")),
                new Document("d5", "我喜欢rust", Map.of("topic", "programming_language", "language", "rust"))
        );

        // 删除之前可能存在的相同ID的文档，避免重复
        vectorStore.delete(List.of("d1", "d2", "d3", "d4", "d5"));

        // 添加新文档
        vectorStore.add(documents);


        List<Document> results = this.vectorStore.similaritySearch(SearchRequest.builder().query("java").topK(2).build());

        //筛选出text和score
        List<Map<String, Object>> list = results.stream().map(document -> {
            Map<String, Object> map = new HashMap<>();
            map.put("text", document.getText());
            //将Double转换成百分比,仅保留两位小数
            map.put("score", String.format("%.2f", document.getScore()));
            return map;
        }).toList();
        System.out.println("相似度搜索结果: " + list);
    }


}
