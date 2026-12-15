package com.brunosong.tablelink.apply;

import java.time.Instant;
import java.util.Map;

// 반영이 내보내는 이벤트: 행의 값 때문에 대상이 변경 하나를 받지 않았다
// 모듈 맨 위 패키지에 두어 다른 모듈(operation)이 받을 수 있게 한다
// key, value 는 받은 메시지 그대로(다시 넣을 때 쓴다), sourceTable·op·rowKey 는 사람이 읽을 것(public.product, u, {"id":306}). rowKey 는 다시 넣기가 키를 꺼낼 때도 쓴다
public record ChangeRejected(String topic, int partition, long offset,
                             String key, String value,
                             String sourceTable, String op, Map<String, Object> rowKey,
                             String reason, Instant rejectedAt) {
}
