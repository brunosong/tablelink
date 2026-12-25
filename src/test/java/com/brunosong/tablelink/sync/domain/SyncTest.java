package com.brunosong.tablelink.sync.domain;

import com.brunosong.tablelink.sync.ColumnMapping;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SyncTest {

    // 확인하는 것: 기본 키가 아닌 컬럼 이름에 SQL 조각이 들어가도 막는다. 키 컬럼만 검사하면 놓친다
    @Test
    void 대상_컬럼_이름에_SQL_조각이_있으면_만들_수_없다() {
        // 준비 : 키 컬럼(item_id)은 정상이고, title 자리에 SQL 조각을 넣는다
        List<ColumnMapping> injected = List.of(
                new ColumnMapping("id", "item_id"),
                new ColumnMapping("name", "title = title OR title")
        );

        // 실행과 확인 : 만들려고 하면 예외가 난다
        assertThrows(IllegalArgumentException.class,
                () -> new Sync(3L, "public.product", "id", 6L, "item", "item_id", injected));
    }

    // 확인하는 것: 시작한 동기화는 멈추지 않고는 지울 수 없다. 흐르는 중에 지우면 커넥터와 슬롯이 남는다
    @Test
    void 시작한_동기화는_멈춰야_지울_수_있다() {
        // 준비 : 동기화를 만들고 시작한다
        Sync sync = new Sync(3L, "public.product", "id", 6L, "item", "item_id",
                List.of(new ColumnMapping("id", "item_id")));
        sync.start();

        // 실행과 확인 : 따라가는 중에는 지울 수 없다
        assertThrows(IllegalStateException.class, sync::checkDeletable);

        // 실행과 확인 : 멈추면 지울 수 있다 (예외가 나지 않는다)
        sync.pause();
        assertDoesNotThrow(sync::checkDeletable);
    }

    // 확인하는 것: 원본 기본 키가 대상 기본 키가 아닌 컬럼으로 가면 만들 수 없다 (불변식 2, table-pick.md 4장)
    // 예전 규칙("대상 기본 키를 채우는 짝이 있나")은 name → item_id 짝이 있어 통과시켰다
    @Test
    void 원본_기본_키가_대상_기본_키로_가지_않으면_만들_수_없다() {
        // 준비 : 대상 기본 키 item_id 는 채우지만, 원본 기본 키 id 는 title 로 간다
        List<ColumnMapping> crossed = List.of(
                new ColumnMapping("id", "title"),
                new ColumnMapping("name", "item_id")
        );

        // 실행과 확인 : 만들려고 하면 예외가 난다
        assertThrows(IllegalArgumentException.class,
                () -> new Sync(3L, "public.product", "id", 6L, "item", "item_id", crossed));
    }

    // 확인하는 것: 멈춘 동기화는 실패로 바뀌지 않는다. 운영자가 멈춘 그때 스케줄러가 실패를 봐도 멈춤이 남아야 한다
    // 실패한 것은 지울 수 있다
    @Test
    void 따라가는_중인_것만_실패로_바뀐다() {
        // 준비 : 동기화를 만들고 시작한 뒤 멈춘다.
        Sync sync = new Sync(3L, "public.product", "id", 6L, "item", "item_id",
                List.of(new ColumnMapping("id", "item_id")));

        sync.start();
        sync.pause();
        Failure failure = new Failure("원본 DB 비밀번호가 맞지 않는다",
                "FATAL: password authentication failed", Instant.parse("2026-12-25T10:00:00Z"));

        // 실행과 확인 : 멈춘 것은 실패로 바꿀 수 없다.
        assertThrows(IllegalStateException.class, () -> sync.fail(failure));

        // 실행과 확인 : 다시 시작해 따라가는 중이면 실패로 바뀌고, 이유가 남고, 지울 수 있다.
        sync.resume();
        sync.fail(failure);

        assertEquals(SyncStatus.FAILED, sync.getStatus());
        assertEquals(failure, sync.getFailure());
        assertDoesNotThrow(sync::checkDeletable);
    }

}
