package com.cm.controller.admin;

import com.cm.annotations.Log;
import com.cm.context.BaseContext;
import com.cm.enumeration.BusinessType;
import com.cm.service.KnowledgeQaService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * @author 31373
 */
@Slf4j
@RestController("adminKnowledgeQaController")
@RequestMapping("/admin/qa")
public class KnowledgeQaController {

    private final KnowledgeQaService knowledgeQaService;

    public KnowledgeQaController(KnowledgeQaService knowledgeQaService){
        this.knowledgeQaService = knowledgeQaService;
    }

    @Log(title = "AI助手", businessType = BusinessType.INSERT)
    @PostMapping(value = "/ask-stream",produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter askQuestionStream(@RequestBody Map<String, String> request){
        String question = request.get("question");
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);
        Long currentId = BaseContext.getCurrentId();
        log.info("用户id:{},问题: {}", currentId, question);
        // 使用AtomicReference来收集AI响应
        AtomicReference<StringBuilder> aiResponse = new AtomicReference<>(new StringBuilder());

        // 需要立即执行耗时任务并保持连接活跃时（如 SSE 流式传输)使用CompletableFuture
        CompletableFuture.runAsync(() -> {
            try {
                //根据问题让大模型调用tool工具
                Stream<String> responseStream = knowledgeQaService.toolStream(request, currentId);
                responseStream.forEach(chunk -> {
                    try {
                        emitter.send(chunk);
                        // 累积AI响应内容
                        aiResponse.get().append(chunk);
                    } catch (IOException e) {
                        emitter.completeWithError(e);
                    }
                });
                // 保存完整的对话历史到Redis
                String fullAnswer = aiResponse.get().toString();
                AssistantMessage assistantMessage = new AssistantMessage(fullAnswer);
                knowledgeQaService.saveChatHistory(currentId, question, assistantMessage);

                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

}
