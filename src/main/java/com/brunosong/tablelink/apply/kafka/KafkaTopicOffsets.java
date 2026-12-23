package com.brunosong.tablelink.apply.kafka;

import com.brunosong.tablelink.apply.Backlog;
import com.brunosong.tablelink.apply.application.port.out.TopicOffsets;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.ListOffsetsResult.ListOffsetsResultInfo;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.KafkaException;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

// 밀린 변경 = 토픽 끝 offset − 반영 그룹(tablelink-apply)이 읽은 offset
@Slf4j
@Component
class KafkaTopicOffsets implements TopicOffsets {

    // Kafka 가 꺼지면 AdminClient 는 기본 60초를 기다린다. 화면이 그동안 멈추지 않게 3초만 기다린다. 평소 답은 0.1초 안이다
    private static final int TIMEOUT_MS = 3_000;

    private final KafkaAdmin kafkaAdmin;
    private final String groupId;

    KafkaTopicOffsets(KafkaAdmin kafkaAdmin, @Value("${spring.kafka.consumer.group-id}") String groupId) {
        this.kafkaAdmin = kafkaAdmin;
        this.groupId = groupId;
    }

    @Override
    public Backlog unread(String topicPrefix) {
        Map<String, Object> config = new HashMap<>(kafkaAdmin.getConfigurationProperties());
        config.put(AdminClientConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, TIMEOUT_MS);
        config.put(AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, TIMEOUT_MS);
        try (AdminClient admin = AdminClient.create(config)) {
            // 이 동기화의 토픽들
            Set<String> topics = admin.listTopics().names().get().stream()
                    .filter(topic -> topic.startsWith(topicPrefix))
                    .collect(Collectors.toSet());

            // 토픽마다 파티션의 끝 offset
            Map<TopicPartition, OffsetSpec> latest = new HashMap<>();
            admin.describeTopics(topics).allTopicNames().get().forEach((topic, description) ->
                    description.partitions().forEach(p -> latest.put(new TopicPartition(topic, p.partition()), OffsetSpec.latest())));
            Map<TopicPartition, ListOffsetsResultInfo> ends = admin.listOffsets(latest).all().get();

            // 반영 그룹이 읽은 offset. 한 번도 읽지 않은 파티션은 없다 → 0
            Map<TopicPartition, OffsetAndMetadata> read = admin.listConsumerGroupOffsets(groupId)
                    .partitionsToOffsetAndMetadata().get();

            return Backlog.of(ends.entrySet().stream()
                    .mapToLong(e -> e.getValue().offset() - (read.containsKey(e.getKey()) ? read.get(e.getKey()).offset() : 0))
                    .sum());
        } catch (ExecutionException | KafkaException e) {   // Kafka 가 꺼졌거나 3초 안에 답하지 않았다
            log.warn("밀린 변경을 읽지 못했다: {}", topicPrefix, e);
            return Backlog.unreadable("Kafka 에서 offset 을 읽지 못했다");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Backlog.unreadable("Kafka 에서 offset 을 읽다가 멈췄다");
        }
    }
}
