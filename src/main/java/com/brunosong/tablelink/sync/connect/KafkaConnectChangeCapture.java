package com.brunosong.tablelink.sync.connect;

import com.brunosong.tablelink.sync.application.port.out.ChangeCapture;
import com.brunosong.tablelink.sync.domain.Sync;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static java.util.Map.entry;

// 나가는 포트 ChangeCapture 를 Kafka Connect + Debezium 으로 구현한다
// 동기화마다 커넥터 하나. 커넥터·슬롯·publication 이름을 같게 둔다 (예: tablelink_sync_8)
@Component
class KafkaConnectChangeCapture implements ChangeCapture {

    private final RestClient connect;
    private final String hostname;
    private final String port;
    private final String dbname;
    private final String username;

    KafkaConnectChangeCapture(@Value("${tablelink.connect.url}") String connectUrl,
                              @Value("${tablelink.source.hostname}") String hostname,
                              @Value("${tablelink.source.port}") String port,
                              @Value("${tablelink.source.dbname}") String dbname,
                              @Value("${tablelink.source.username}") String username) {
        this.connect = RestClient.create(connectUrl);
        this.hostname = hostname;
        this.port = port;
        this.dbname = dbname;
        this.username = username;
    }

    @Override
    public void start(Sync sync) {
        String name = connectorName(sync);
        Map<String, String> config = Map.ofEntries(
                entry("connector.class", "io.debezium.connector.postgresql.PostgresConnector"),
                entry("plugin.name", "pgoutput"),
                entry("database.hostname", hostname),
                entry("database.port", port),
                entry("database.dbname", dbname),
                entry("database.user", username),
                entry("database.password", "${env:SOURCE_DB_PASSWORD}"),   // 비밀번호는 Connect 가 자기 환경 변수에서 읽는다. 앱은 모른다
                entry("topic.prefix", "tablelink"),                         // 토픽 tablelink.public.product 를 그대로 쓴다
                entry("table.include.list", sync.getSourceTable()),
                entry("slot.name", name),
                entry("publication.name", name),
                entry("publication.autocreate.mode", "filtered"));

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

    // 커넥터·슬롯·publication 이름. 동기화마다 하나
    private static String connectorName(Sync sync) {
        return "tablelink_sync_" + sync.getId();
    }
}
