package com.brunosong.tablelink.sync.connect;

import com.brunosong.tablelink.database.DatabaseAddress;
import com.brunosong.tablelink.sync.CaptureStatus;
import com.brunosong.tablelink.sync.application.port.out.ChangeCapture;
import com.brunosong.tablelink.sync.domain.ConnectorState;
import com.brunosong.tablelink.sync.domain.Sync;
import com.brunosong.tablelink.sync.domain.TableRules;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import javax.sql.DataSource;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static java.util.Map.entry;

// 나가는 포트 ChangeCapture 를 Kafka Connect + Debezium 으로 구현한다
// 동기화마다 커넥터 하나. 커넥터·슬롯·publication 이름을 같게 둔다 (예: tablelink_sync_8). 신호 테이블은 tablelink_signal_8
@Component
@Slf4j
class KafkaConnectChangeCapture implements ChangeCapture {

    private final RestClient connect;

    KafkaConnectChangeCapture(@Value("${tablelink.connect.url}") String connectUrl) {
        this.connect = RestClient.create(connectUrl);
    }

    @Override
    public void start(Sync sync, DataSource sourceDb, DatabaseAddress address) {
        JdbcTemplate source = new JdbcTemplate(sourceDb);   // 신호 테이블을 만들려고 앱이 원본 DB 에 직접 붙는다. 연결은 유스케이스가 빌려 준다
        String name = connectorName(sync);

        // 신호 테이블을 커넥터보다 먼저 만든다. 커넥터가 켜질 때 publication 에 이 테이블을 넣기 때문이다
        // 컬럼은 Debezium 이 정한 모양이다. 이미 있으면 그대로 둔다 (시작이 중간에 실패해 다시 눌러도 되게)
        String signalTable = signalTableName(sync);
        source.execute("CREATE TABLE IF NOT EXISTS " + signalTable
                + " (id VARCHAR(42) PRIMARY KEY, type VARCHAR(32) NOT NULL, data VARCHAR(2048))");

        Map<String, String> config = Map.ofEntries(
                entry("connector.class", "io.debezium.connector.postgresql.PostgresConnector"),
                entry("plugin.name", "pgoutput"),
                entry("database.hostname", address.host()),                  // 동기화가 고른 원본 DB 의 주소 (picked-db.md)
                entry("database.port", String.valueOf(address.port())),
                entry("database.dbname", address.dbname()),
                entry("database.user", address.username()),
                entry("database.password", address.passwordReference()),     // 비밀번호가 아니라 ${file:...}. Connect 가 비밀 파일에서 읽는다
                entry("topic.prefix", name),                                // 커넥터 이름과 같다. 토픽은 tablelink_sync_19.public.memo (ADR 0003)
                entry("table.include.list", sync.getSourceTable()),
                entry("slot.name", name),
                entry("publication.name", name),
                entry("publication.autocreate.mode", "filtered"),
                entry("signal.data.collection", "public." + signalTable));   // 다시 넣기 신호를 이 테이블에서 읽는다

        // POST /connectors : 커넥터를 만든다. Connect 가 슬롯과 publication 을 만들고 초기 복사부터 한다
        connect.post().uri("/connectors")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", name, "config", config))
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void pause(Sync sync) {
        // PUT /connectors/{name}/pause : 커넥터를 멈춘다. 슬롯은 남아 그동안의 변경을 붙잡아 둔다
        connect.put().uri("/connectors/{name}/pause", connectorName(sync))
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void resume(Sync sync) {
        // PUT /connectors/{name}/resume : 멈춘 자리(슬롯 위치)부터 다시 읽는다
        connect.put().uri("/connectors/{name}/resume", connectorName(sync))
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void remove(Sync sync, DataSource sourceDb) {
        JdbcTemplate source = new JdbcTemplate(sourceDb);   // 슬롯·publication·신호 테이블을 지우려고 원본 DB 에 직접 붙는다
        String name = connectorName(sync);

        // 1. DELETE /connectors/{name} : 커넥터를 지운다. 슬롯과 publication 은 남는다 (S-2a 에서 봄)
        //    이미 없으면(404) 지운 것으로 본다. 앞선 지우기가 중간에 실패했어도 다시 누르면 이어서 지워진다
        connect.delete().uri("/connectors/{name}", name)
                .retrieve()
                .onStatus(status -> status.value() == 404, (request, response) -> { })
                .toBodilessEntity();

        // 2. 슬롯을 지운다. 남기면 아무도 안 읽는 WAL 을 원본 DB 가 계속 붙잡는다
        //    커넥터를 지워도 task 가 원본 DB 연결을 끊는 건 조금 뒤라, 슬롯이 놓일 때까지 기다린다
        //    있을 때만 지운다. 다시 지우기를 눌러도 에러가 나지 않게
        waitUntilSlotReleased(source, name);
        source.query("SELECT pg_drop_replication_slot(slot_name) FROM pg_replication_slots WHERE slot_name = ?",
                rs -> null, name);

        // 3. publication 을 지운다. 이름은 우리가 만든 것(tablelink_sync_ + 숫자)이라 그대로 붙여도 된다
        source.execute("DROP PUBLICATION IF EXISTS " + name);

        // 4. 신호 테이블을 지운다. 다시 넣기를 위해 우리가 원본에 만든 테이블이다
        source.execute("DROP TABLE IF EXISTS " + signalTableName(sync));
    }

    @Override
    public boolean reread(Sync sync, DataSource sourceDb, Map<String, Long> key) {
        JdbcTemplate source = new JdbcTemplate(sourceDb);   // 행이 있는지 보고 신호를 넣으려고 원본 DB 에 직접 붙는다
        // 키 컬럼마다 "컬럼 = 값" 을 AND 로 잇는다. 값이 long 이라 OR 1=1 같은 글자가 섞일 자리가 없다 (retry.md 7장)
        String condition = key.entrySet().stream()
                .map(column -> column.getKey() + " = " + column.getValue())
                .collect(Collectors.joining(" AND "));
        String table = sync.getSourceTable();

        // 1. 원본에 그 행이 있나. 없으면 Debezium 이 읽을 것이 없다 (retry.md 4장)
        Boolean exists = source.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM " + table + " WHERE " + condition + ")", Boolean.class);
        if (!Boolean.TRUE.equals(exists)) {
            return false;
        }

        // 2. 신호 테이블에 한 줄. Debezium 이 원본의 지금 값을 다시 읽어 op = r 로 보낸다
        String data = """
                {"data-collections":["%s"],"type":"incremental",\
                "additional-conditions":[{"data-collection":"%s","filter":"%s"}]}"""
                .formatted(table, table, condition);
        source.update("INSERT INTO " + signalTableName(sync) + " (id, type, data) VALUES (?, 'execute-snapshot', ?)",
                UUID.randomUUID().toString(), data);
        return true;
    }

    @Override
    public CaptureStatus status(Sync sync, DataSource sourceDb) {
        String name = connectorName(sync);

        // GET /connectors/{name}/status : {"connector":{"state":"RUNNING"}, "tasks":[{"state":"RUNNING"}]}
        JsonNode status;
        try {
            status = connect.get().uri("/connectors/{name}/status", name).retrieve().body(JsonNode.class);
        } catch (RestClientException e) {   // Connect 가 꺼졌거나, 커넥터가 없다(404)
            log.warn("커넥터 상태를 읽지 못했다: {}", name, e);
            return CaptureStatus.unreadable("Kafka Connect 에서 커넥터 상태를 읽지 못했다");
        }
        JsonNode tasks = status.get("tasks");
        String taskState = tasks.isEmpty() ? "없음" : tasks.get(0).get("state").asString();

        // 슬롯이 쓰이는 중인가, 이 슬롯 때문에 원본이 지우지 못하고 붙잡은 WAL 크기
        Map<String, Object> slot;
        try {
            slot = new JdbcTemplate(sourceDb).queryForMap("""
                    SELECT active, pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)) AS held
                    FROM pg_replication_slots WHERE slot_name = ?""", name);
        } catch (DataAccessException e) {   // 원본이 꺼졌거나, 슬롯이 없다
            log.warn("원본 슬롯을 읽지 못했다: {}", name, e);
            return CaptureStatus.unreadable("원본 DB 에서 슬롯을 읽지 못했다");
        }

        return new CaptureStatus(status.get("connector").get("state").asString(), taskState,
                (Boolean) slot.get("active"), (String) slot.get("held"));
    }

    @Override
    public Optional<ConnectorState> connectorState(Sync sync) {
        String name = connectorName(sync);

        // GET /connectors/{name}/status : FAILED 면 connector 나 tasks[0] 에 trace 가 붙는다
        JsonNode status;
        try {
            status = connect.get().uri("/connectors/{name}/status", name).retrieve().body(JsonNode.class);
        } catch (RestClientException e) {   // Connect 가 다시 뜨는 중이거나 꺼졌다. 뜨는 동안은 404 도 준다 (F-2 실험)
            log.warn("커넥터 상태를 묻지 못했다. 다음에 다시 묻는다: {} ({})", name, e.getMessage());
            return Optional.empty();
        }

        JsonNode connector = status.get("connector");
        JsonNode task = status.get("tasks").isEmpty() ? null : status.get("tasks").get(0);
        String trace = text(task, "trace") != null ? text(task, "trace") : text(connector, "trace");
        return Optional.of(new ConnectorState(text(connector, "state"), text(task, "state"), trace));
    }

    // 슬롯을 쥔 연결이 끊길 때까지 0.5초마다 본다. 최대 10초
    // 연결을 강제로 끊지(pg_terminate_backend) 않는다. 원본은 고객의 DB 다
    private static void waitUntilSlotReleased(JdbcTemplate source, String name) {
        for (int i = 0; i < 20; i++) {
            Boolean active = source.query("SELECT active FROM pg_replication_slots WHERE slot_name = ?",
                    rs -> rs.next() && rs.getBoolean(1), name);
            if (!Boolean.TRUE.equals(active)) {
                return;   // 놓였거나 슬롯이 없다
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        // 409 로 돌려준다. 커넥터는 이미 지워졌으니 잠시 뒤 다시 지우면 이어서 지워진다
        throw new IllegalStateException("슬롯 " + name + " 이 아직 쓰이고 있다. 잠시 뒤 다시 지운다");
    }

    // 커넥터·슬롯·publication 이름. 동기화마다 하나
    private static String connectorName(Sync sync) {
        return "tablelink_sync_" + sync.getId();
    }

    // 다시 넣기 신호를 받는 원본 테이블. 동기화마다 하나 (retry.md 5장)
    private static String signalTableName(Sync sync) {
        return TableRules.SIGNAL_TABLE_PREFIX + sync.getId();
    }

    // 필드가 없으면 null. trace 는 FAILED 일 때만 있다
    private static String text(JsonNode node, String field) {
        return node != null && node.has(field) ? node.get(field).asString() : null;
    }
}
