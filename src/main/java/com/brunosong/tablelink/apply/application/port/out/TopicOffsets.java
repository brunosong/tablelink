package com.brunosong.tablelink.apply.application.port.out;

import com.brunosong.tablelink.apply.Backlog;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

// Kafka 의 offset (나가는 포트)
@SecondaryPort
public interface TopicOffsets {

    // 이름이 topicPrefix 로 시작하는 토픽들의 (끝 offset − 반영 그룹이 읽은 offset) 합. Kafka 가 답하지 않으면 unreadable
    Backlog unread(String topicPrefix);
}
