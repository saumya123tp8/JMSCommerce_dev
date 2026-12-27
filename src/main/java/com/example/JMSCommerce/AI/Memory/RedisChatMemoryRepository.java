
package com.example.JMSCommerce.AI.Memory;

import com.example.JMSCommerce.DTOs.AI.AiChatMessageRecord;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Repository
public class RedisChatMemoryRepository implements ChatMemoryRepository {

    private static final String KEY_PREFIX = "ai:memory:";
    private static final String INDEX_KEY = "ai:memory:conversations";

    private static final Duration MEMORY_TTL = Duration.ofHours(24);

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisChatMemoryRepository(
            @Qualifier("aiRedisTemplate")
            RedisTemplate<String, String> redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<String> findConversationIds() {

        long cutoff = System.currentTimeMillis()
                - MEMORY_TTL.toMillis();

        redisTemplate.opsForZSet()
                .removeRangeByScore(INDEX_KEY, 0, cutoff);

        Set<String> conversationIds =
                redisTemplate.opsForZSet()
                        .rangeByScore(
                                INDEX_KEY,
                                cutoff,
                                Double.POSITIVE_INFINITY
                        );

        return conversationIds == null
                ? List.of()
                : new ArrayList<>(conversationIds);
    }

    @Override
    public List<Message> findByConversationId(String conversationId) {

        String key = buildKey(conversationId);

        String json = redisTemplate.opsForValue().get(key);

        if (json == null) {
            redisTemplate.opsForZSet()
                    .remove(INDEX_KEY, conversationId);

            return List.of();
        }

        try {

            List<AiChatMessageRecord> records =
                    objectMapper.readValue(
                            json,
                            new TypeReference<List<AiChatMessageRecord>>() {}
                    );

            return records.stream()
                    .map(this::toMessage)
                    .toList();

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Failed to deserialize AI conversation history",
                    exception
            );
        }
    }

    @Override
    public void saveAll(
            String conversationId,
            List<Message> messages
    ) {

        String key = buildKey(conversationId);

        if (messages.isEmpty()) {
            deleteByConversationId(conversationId);
            return;
        }

        List<AiChatMessageRecord> records = messages.stream()
                .map(this::toRecord)
                .toList();

        try {

            String json = objectMapper.writeValueAsString(records);

            // Store the complete conversation atomically as one Redis value.
            redisTemplate.opsForValue()
                    .set(key, json, MEMORY_TTL);

            // Maintain a sorted index of active conversations.
            redisTemplate.opsForZSet()
                    .add(
                            INDEX_KEY,
                            conversationId,
                            System.currentTimeMillis()
                    );

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Failed to serialize AI conversation history",
                    exception
            );
        }
    }

    @Override
    public void deleteByConversationId(String conversationId) {

        redisTemplate.delete(buildKey(conversationId));

        redisTemplate.opsForZSet()
                .remove(INDEX_KEY, conversationId);
    }

    private String buildKey(String conversationId) {
        return KEY_PREFIX + conversationId;
    }

    private AiChatMessageRecord toRecord(Message message) {

        return new AiChatMessageRecord(
                message.getMessageType().name(),
                message.getText()
        );
    }

    private Message toMessage(AiChatMessageRecord record) {

        return switch (record.messageType()) {

            case "USER" ->
                    new UserMessage(record.content());

            case "ASSISTANT" ->
                    new AssistantMessage(record.content());

            case "SYSTEM" ->
                    new SystemMessage(record.content());

            default -> throw new IllegalArgumentException(
                    "Unsupported AI message type: " + record.messageType()
            );
        };
    }
}
