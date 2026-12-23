package com.brunosong.tablelink.apply.application.service;

import com.brunosong.tablelink.apply.Backlog;
import com.brunosong.tablelink.apply.ChangeBacklog;
import com.brunosong.tablelink.apply.application.port.out.TopicOffsets;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class ChangeBacklogService implements ChangeBacklog {

    private final TopicOffsets topicOffsets;

    @Override
    public Backlog count(Long syncId) {
        // 동기화 하나의 토픽은 이름이 tablelink_sync_{id}. 으로 시작한다 (ADR 0003)
        return topicOffsets.unread("tablelink_sync_" + syncId + ".");
    }
}
