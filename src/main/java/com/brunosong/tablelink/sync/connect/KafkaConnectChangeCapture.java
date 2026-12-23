package com.brunosong.tablelink.sync.connect;

import com.brunosong.tablelink.sync.application.port.out.ChangeCapture;
import com.brunosong.tablelink.sync.domain.Sync;
import com.brunosong.tablelink.sync.domain.TableRules;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static java.util.Map.entry;

// 나가는 포트 ChangeCapture 를 Kafka Connect + Debezium 으로 구현한다
// 동기화마다 커넥터 하나. 커넥터·슬롯·publication 이름을 같게 둔다 (예: tablelink_sync_8). 신호 테이블은 tablelink_signal_8
@Component
class KafkaConnectChangeCapture implements ChangeCapture {

    private final RestClient connect;
    private final String hostname;
    private final String port;
    private final String dbname;
    private final String username;
    private final JdbcTemplate source;   // 신호 테이블을 만들고, 슬롯·publication·신호 테이블을 지우려고 앱이 원본 DB 에 직접 붙는다

    KafkaConnectChangeCapture(@Value("${tablelink.connect.url}") String connectUrl,
                              @Value("${tablelink.source.hostname}") String hostname,
                              @Value("${tablelink.source.port}") String port,
                              @Value("${tablelink.source.dbname}") String dbname,
                              @Value("${tablelink.source.username}") String username,
                              @Value("${tablelink.source.jdbc-url}") String jdbcUrl,
                              @Value("${tablelink.source.password}") String password) {
        this.connect = RestClient.create(connectUrl);
        this.hostname = hostname;
        this.port = port;
        this.dbname = dbname;
        this.username = username;
        // 원본 DB 연결은 빈으로 만들지 않는다. 빈으로 만들면 앱 DB 자동 설정이 꺼진다 (JdbcTargetTable 과 같다)
        this.source = new JdbcTemplate(DataSourceBuilder.create()
                .url(jdbcUrl).username(username).password(password).build());
    }

    @Override
    public void start(Sync sync) {
        String name = connectorName(sync);

        // 신호 테이블을 커넥터보다 먼저 만든다. 커넥터가 켜질 때 publication 에 이 테이블을 넣기 때문이다
        // 컬럼은 Debezium 이 정한 모양이다. 이미 있으면 그대로 둔다 (시작이 중간에 실패해 다시 눌러도 되게)
        String signalTable = signalTableName(sync);
        source.execute("CREATE TABLE IF NOT EXISTS " + signalTable
                + " (id VARCHAR(42) PRIMARY KEY, type VARCHAR(32) NOT NULL, data VARCHAR(2048))");

        Map<String, String> config = Map.ofEntries(
                entry("connector.class", "io.debezium.connector.postgresql.PostgresConnector"),
                entry("plugin.name", "pgoutput"),
                entry("database.hostname", hostname),
                entry("database.port", port),
                entry("database.dbname", dbname),
                entry("database.user", username),
                entry("database.password", "${env:SOURCE_DB_PASSWORD}"),   // 비밀번호는 Connect 가 자기 환경 변수에서 읽는다. 앱은 모른다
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
    public void remove(Sync sync) {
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
        waitUntilSlotReleased(name);
        source.query("SELECT pg_drop_replication_slot(slot_name) FROM pg_replication_slots WHERE slot_name = ?",
                rs -> null, name);

        // 3. publication 을 지운다. 이름은 우리가 만든 것(tablelink_sync_ + 숫자)이라 그대로 붙여도 된다
        source.execute("DROP PUBLICATION IF EXISTS " + name);

        // 4. 신호 테이블을 지운다. 다시 넣기를 위해 우리가 원본에 만든 테이블이다
        source.execute("DROP TABLE IF EXISTS " + signalTableName(sync));
    }

    @Override
    public boolean reread(Sync sync, Map<String, Long> key) {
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

    // 슬롯을 쥔 연결이 끊길 때까지 0.5초마다 본다. 최대 10초
    // 연결을 강제로 끊지(pg_terminate_backend) 않는다. 원본은 고객의 DB 다
    private void waitUntilSlotReleased(String name) {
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
}
