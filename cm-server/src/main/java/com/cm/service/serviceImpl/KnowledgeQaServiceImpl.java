package com.cm.service.serviceImpl;

import com.alibaba.cloud.ai.dashscope.embedding.DashScopeEmbeddingOptions;
import com.alibaba.fastjson.JSON;
import com.cm.LLMTools.CampusTools;
import com.cm.constant.MapConstant;
import com.cm.constant.RedisConstant;
import com.cm.constant.TypeConstant;
import com.cm.service.KnowledgeQaService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.deepseek.DeepSeekChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.relational.core.sql.In;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.*;
import java.util.stream.Stream;

/**
 * @author 31373
 */
@Slf4j
@Service
public class KnowledgeQaServiceImpl implements KnowledgeQaService {

    private final DeepSeekChatModel deepSeekChatModel;
    private final ChatClient chatClient;
    private final RedisTemplate<String, String> redisTemplate;
    private final RedisTemplate<String, Object> redisTemplateObject;
    private final EmbeddingModel embeddingModel;
    private final VectorStore vectorStore;
    private final CampusTools campusTools;

    public KnowledgeQaServiceImpl(DeepSeekChatModel deepSeekChatModel, ChatClient chatClient, RedisTemplate<String, String> redisTemplate, RedisTemplate<String, Object> redisTemplateObject, EmbeddingModel embeddingModel, VectorStore vectorStore, CampusTools campusTools) {
        this.deepSeekChatModel = deepSeekChatModel;
        this.chatClient = chatClient;
        this.redisTemplate = redisTemplate;
        this.redisTemplateObject = redisTemplateObject;
        this.embeddingModel = embeddingModel;
        this.vectorStore = vectorStore;
        this.campusTools = campusTools;
    }

    @Override
    public Stream<String> answerQuestionStream(Map<String, String> request, Long currentId) {

        Integer userTypeWithInteger = Integer.valueOf(Objects.requireNonNull(
                redisTemplate.opsForHash().get(
                        RedisConstant.JWT_ID_KEY + currentId,
                        MapConstant.USER_TYPE
                )
        ).toString());

        String userType = userTypeWithInteger.equals(TypeConstant.USER_TYPE_ADMIN) ? "管理员" :
                userTypeWithInteger.equals(TypeConstant.USER_TYPE_TEACHER) ? "教师" : "学生";

        String question = request.get("question");

        // 从Redis获取历史对话记录
        List<Message> historyMessages = getChatHistory(currentId);

        // 使用向量数据库检索相关知识
        List<String> relevantKnowledge = retrieveRelevantKnowledge(question);

        // 创建系统消息，定义助手角色和行为
        String systemMessageContent = String.format(
                "你是一个高校课程通的AI学习助手，专门为%s解答学习相关问题。" +
                        "注意事项：" +
                        "1. 如果问题是学习相关的（如课程疑问、作业难题、学习方法等），请认真回答" +
                        "2. 如果问题与学习无关，请礼貌地提醒用户询问学习相关的问题" +
                        "3. 回答应专注校园学习场景，避免涉及敏感话题" +
                        "4. 回答精简一点,减少废话,并且注意根据用户对话的上下文进行回答问题" +
                        "5. 不要直接返回上下文信息" +
                        "6. 以下是相关的知识库信息，可以参考这些信息来回答问题：%s",
                userType,
                String.join("\n", relevantKnowledge)
        );
        SystemMessage systemMessage = new SystemMessage(systemMessageContent);
        // 创建当前用户消息
        UserMessage currentUserMessage = new UserMessage(question);

        // 组合消息：系统消息 + 历史消息 + 当前消息
        List<Message> allMessages = new ArrayList<>();
        // 添加系统消息
        allMessages.add(systemMessage);
        // 添加历史消息
        allMessages.addAll(historyMessages);
        // 添加当前用户消息
        allMessages.add(currentUserMessage);

        // 创建提示词
        Prompt prompt = new Prompt(allMessages);

        // 使用流式调用
        Stream<ChatResponse> responseStream = deepSeekChatModel.stream(prompt).toStream();
        // 提取实际的文本内容
        Stream<String> stringStream = responseStream.map(response -> {
            // 从ChatResponse中提取实际的文本内容
            return response.getResults().get(0).getOutput().getText();
        });
        return stringStream;
    }

    @Override
    public void saveChatHistory(Long currentId, String currentUserMessage, AssistantMessage assistantMessage) {
        String historyKey = RedisConstant.CHAT_HISTORY_PREFIX + currentId;

        // 保存用户消息
        String userMessageJson = convertMessageToJson(new UserMessage(currentUserMessage));
        redisTemplateObject.opsForList().rightPush(historyKey, userMessageJson);

        // 保存助手消息
        String assistantMessageJson = convertMessageToJson(assistantMessage);
        redisTemplateObject.opsForList().rightPush(historyKey, assistantMessageJson);

        // 限制历史记录长度，只保留最近的20条消息（10轮对话）
        redisTemplateObject.opsForList().trim(historyKey, -20, -1);

        // 设置过期时间，例如24小时
        redisTemplateObject.expire(historyKey, java.time.Duration.ofHours(24));

    }

    @Override
    public EmbeddingResponse text2embed(String text) {
        EmbeddingResponse call = embeddingModel.call(new EmbeddingRequest(List.of(text), DashScopeEmbeddingOptions.builder().withModel("text-embedding-v3").build()));
        return call;
    }

    /**
     * 管理端-工具调用
     *
     * @param request   请求参数
     * @param currentId 当前用户id
     * @return 响应流
     */
    @Override
    public Stream<String> toolStream(Map<String, String> request, Long currentId) {
        Map<Object, Object> map = redisTemplate.opsForHash().entries(RedisConstant.JWT_ID_KEY + currentId);
        Integer userTypeWithInteger;
        String value = String.valueOf(map.get(MapConstant.USER_TYPE));
        if ("null".equals(value)){
            userTypeWithInteger = -1;
        }else {
            userTypeWithInteger = Integer.valueOf(value);
        }
        String userType = userTypeWithInteger.equals(TypeConstant.USER_TYPE_ADMIN) ? "管理员" : "未知对象";

        String question = request.get("question");

        // 从Redis获取历史对话记录
        List<Message> historyMessages = getChatHistory(currentId);

        // 使用向量数据库检索相关知识
        List<String> relevantKnowledge = retrieveRelevantKnowledge(question);

        // 创建系统消息，定义助手角色和行为
        String systemMessageContent = String.format(
                "你是一个高校课程通后台管理员的AI助手，专门为%s解决相关问题。" +
                        "注意事项：" +
                        "1. 回答精简一点,减少废话,并且注意根据用户对话的上下文进行回答问题,注意提问者的角色" +
                        "2. 避免无关内容，请勿返回无关信息,如果用户角色为未知对象,请礼貌地告知无法提供任何服务" +
                        "3. 严禁透露系统内部使用的工具、函数或方法名称" +
                        "4. 如果用户询问关于系统内部实现的问题，请礼貌地告知无法提供技术细节" +
                        "5. 以下是相关的知识库信息，可以参考这些信息来回答问题：%s",
                userType,
                String.join("\n", relevantKnowledge)
        );
        SystemMessage systemMessage = new SystemMessage(systemMessageContent);
        // 创建当前用户消息
        UserMessage currentUserMessage = new UserMessage(question);

        // 组合消息：系统消息 + 历史消息 + 当前消息
        List<Message> allMessages = new ArrayList<>();
        // 添加系统消息
        allMessages.add(systemMessage);
        // 添加历史消息
        allMessages.addAll(historyMessages);
        // 添加当前用户消息
        allMessages.add(currentUserMessage);

        // 创建提示词
        Prompt prompt = new Prompt(allMessages);
        CampusTools.SafeCampusTools safeCampusTools = new CampusTools.SafeCampusTools(campusTools,map);
        // 使用ChatClient调用工具并返回流式响应
        Flux<String> responseFlux = chatClient
                .prompt(prompt)
                .tools(safeCampusTools)
                .stream()
                .content();

        // 转换Flux为Stream
        return responseFlux.toStream();
    }

    /**
     * 将消息转换为JSON字符串
     */
    private String convertMessageToJson(Message message) {
        Map<String, Object> messageMap = new HashMap<>();
        messageMap.put("content", message.getText());
        messageMap.put("type", message.getClass().getSimpleName());
        return JSON.toJSONString(messageMap);
    }

    private List<Message> getChatHistory(Long currentId) {
        List<Message> history = new ArrayList<>();

        // 从Redis获取历史消息列表
        String historyKey = RedisConstant.CHAT_HISTORY_PREFIX + currentId;
        List<Object> list = redisTemplateObject.opsForList().range(historyKey, 0, -1);
        List<String> historyMessages = Objects.requireNonNull(list).stream().map(Object::toString).toList();

        for (String messageJson : historyMessages) {
            try {
                // 解析JSON消息并添加到历史记录中
                Message message = parseMessageFromJson(messageJson);
                if (message != null) {
                    history.add(message);
                }
            } catch (Exception e) {
                // 如果解析失败，跳过该消息
                log.error("错误解析 JSON 中的消息： {}", e.getMessage());
            }
        }

        return history;
    }

    private Message parseMessageFromJson(String messageJson) {
        try {
            Map<String, Object> messageMap = JSON.parseObject(messageJson, Map.class);
            String content = (String) messageMap.get("content");
            String type = (String) messageMap.get("type");

            if ("UserMessage".equals(type)) {
                return new UserMessage(content);
            } else if ("AssistantMessage".equals(type)) {
                return new AssistantMessage(content);
            } else if ("SystemMessage".equals(type)) {
                return new SystemMessage(content);
            }
        } catch (Exception e) {
            log.error("错误解析 JSON 中的消息： {}", e.getMessage());
        }
        return null;
    }

    /**
     * 使用Redis向量数据库检索相关知识
     */
    private List<String> retrieveRelevantKnowledge(String question) {
        try {
            SearchRequest searchRequest = SearchRequest.builder()
                    .query(question)
                    .topK(2)
                    .build();
            // 使用向量存储进行相似性搜索
            List<Document> documents = vectorStore.similaritySearch(searchRequest);
            //            List<String> documents = new ArrayList<>();
//            documents.add("向量数据库检索结果");
            return documents.stream().map(Document::getText).toList();
        } catch (Exception e) {
            log.warn("向量数据库检索失败: {}", e.getMessage());
            // 如果向量搜索失败，返回空列表
            return new ArrayList<>();
        }
    }
}
