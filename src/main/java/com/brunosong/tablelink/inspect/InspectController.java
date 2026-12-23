package com.brunosong.tablelink.inspect;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClient;

import javax.sql.DataSource;
import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Collectors;

// DB 보기: 원본 → Connect → Kafka → 대상 → 앱 DB 순서로 지금 상태를 보인다
@Controller
class InspectController {

    private static final int LIMIT = 100;        // 테이블마다 보이는 줄 수
    private static final int CELL_MAX = 120;     // 컬럼 하나에 보이는 글자 수. 넘으면 줄이고 전체는 마우스를 올려 본다

    private final JdbcTemplate source;
    private final JdbcTemplate target;
    private final JdbcTemplate app;
    private final RestClient connect;
    private final KafkaAdmin kafkaAdmin;
    private final String groupId;
    private final Map<String, String> addresses;

    InspectController(DataSource appDataSource, KafkaAdmin kafkaAdmin,
                      @Value("${spring.datasource.url}") String appUrl,
                      @Value("${tablelink.inspect.source.jdbc-url}") String sourceUrl,
                      @Value("${tablelink.inspect.source.username}") String sourceUser,
                      @Value("${tablelink.inspect.source.password}") String sourcePassword,
                      @Value("${tablelink.inspect.target.url}") String targetUrl,
                      @Value("${tablelink.inspect.target.username}") String targetUser,
                      @Value("${tablelink.inspect.target.password}") String targetPassword,
                      @Value("${tablelink.connect.url}") String connectUrl,
                      @Value("${spring.kafka.consumer.group-id}") String groupId) {
        this.source = jdbc(sourceUrl, sourceUser, sourcePassword);
        this.target = jdbc(targetUrl, targetUser, targetPassword);
        this.app = new JdbcTemplate(appDataSource);
        this.connect = RestClient.create(connectUrl);
        this.kafkaAdmin = kafkaAdmin;
        this.groupId = groupId;
        this.addresses = Map.of("source", sourceUrl, "target", targetUrl, "app", appUrl,
                "connect", connectUrl, "kafka", groupId);
    }

    @GetMapping("/inspect")
    String inspect(@RequestParam(defaultValue = "false") boolean auto, Model model) {
        List<Section> sections = List.of(
                section("원본 DB", "source", () -> {
                    List<Grid> grids = new ArrayList<>(tables(source));
                    grids.add(query(source, "복제 슬롯", """
                            SELECT slot_name, plugin, active, active_pid,
                                   pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)) AS held_wal,
                                   confirmed_flush_lsn
                            FROM pg_replication_slots ORDER BY slot_name"""));
                    grids.add(query(source, "publication", """
                            SELECT p.pubname, string_agg(t.schemaname || '.' || t.tablename, ', ') AS tables
                            FROM pg_publication p LEFT JOIN pg_publication_tables t ON t.pubname = p.pubname
                            GROUP BY p.pubname ORDER BY p.pubname"""));
                    return grids;
                }),
                section("Kafka Connect", "connect", () -> List.of(connectors())),
                section("Kafka", "kafka", () -> List.of(consumerOffsets())),
                section("대상 DB", "target", () -> tables(target)),
                section("앱 DB", "app", () -> tables(app)));
        model.addAttribute("sections", sections);
        model.addAttribute("auto", auto);
        return "inspect/index";
    }

    // 한 컬럼을 읽다 실패해도(DB 가 꺼짐 등) 화면 전체는 그린다
    private Section section(String title, String kind, Supplier<List<Grid>> grids) {
        try {
            return new Section(title, kind, addresses.get(kind), grids.get(), null);
        } catch (RuntimeException e) {
            return new Section(title, kind, addresses.get(kind), List.of(), e.getMessage());
        }
    }

    // public 스키마의 테이블을 모두. Flyway 기록은 뺀다
    private List<Grid> tables(JdbcTemplate jdbc) {
        List<String> names = jdbc.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = 'public' AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history'
                ORDER BY table_name""", String.class);
        List<Grid> grids = new ArrayList<>();
        for (String name : names) {
            String quoted = "\"" + name.replace("\"", "\"\"") + "\"";
            Long count = jdbc.queryForObject("SELECT count(*) FROM " + quoted, Long.class);
            Grid grid = query(jdbc, name, "SELECT * FROM " + quoted + " ORDER BY 1 LIMIT " + LIMIT);
            grids.add(new Grid(grid.name(), count, grid.columns(), grid.rows()));
        }
        return grids;
    }

    private Grid query(JdbcTemplate jdbc, String name, String sql) {
        return jdbc.query(sql, rs -> {
            ResultSetMetaData meta = rs.getMetaData();
            List<String> columns = new ArrayList<>();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                columns.add(meta.getColumnLabel(i));
            }
            List<List<Cell>> rows = new ArrayList<>();
            while (rs.next()) {
                List<Cell> row = new ArrayList<>();
                for (int i = 1; i <= columns.size(); i++) {
                    row.add(Cell.of(rs.getObject(i)));
                }
                rows.add(row);
            }
            return new Grid(name, rows.size(), columns, rows);
        });
    }

    // GET /connectors?expand=status 를 줄로 편다
    private Grid connectors() {
        Map<String, Map<String, Object>> body = connect.get().uri("/connectors?expand=status").retrieve()
                .body(new ParameterizedTypeReference<>() {});
        List<List<Cell>> rows = new ArrayList<>();
        body.forEach((name, info) -> {
            Map<?, ?> status = (Map<?, ?>) info.get("status");
            Map<?, ?> connector = (Map<?, ?>) status.get("connector");
            String tasks = ((List<?>) status.get("tasks")).stream()
                    .map(t -> "task " + ((Map<?, ?>) t).get("id") + " " + ((Map<?, ?>) t).get("state"))
                    .collect(Collectors.joining(", "));
            rows.add(List.of(Cell.of(name), Cell.of(connector.get("state")), Cell.of(tasks), Cell.of(connector.get("worker_id"))));
        });
        return new Grid("커넥터", rows.size(), List.of("name", "state", "tasks", "worker"), rows);
    }

    // 반영(컨슈머 그룹)이 어디까지 읽었나와 토픽 끝. 차이가 밀린 변경이다
    private Grid consumerOffsets() {
        try (AdminClient admin = AdminClient.create(kafkaAdmin.getConfigurationProperties())) {
            Map<TopicPartition, OffsetAndMetadata> committed = admin.listConsumerGroupOffsets(groupId)
                    .partitionsToOffsetAndMetadata().get(5, TimeUnit.SECONDS);
            Map<TopicPartition, OffsetSpec> latest = committed.keySet().stream()
                    .collect(Collectors.toMap(tp -> tp, tp -> OffsetSpec.latest()));
            var ends = admin.listOffsets(latest).all().get(5, TimeUnit.SECONDS);
            List<List<Cell>> rows = new ArrayList<>();
            committed.forEach((tp, offset) -> {
                long end = ends.get(tp).offset();
                rows.add(List.of(Cell.of(tp.topic()), Cell.of(tp.partition()), Cell.of(offset.offset()),
                        Cell.of(end), Cell.of(end - offset.offset())));
            });
            return new Grid("컨슈머 그룹 " + groupId, rows.size(),
                    List.of("topic", "partition", "읽은 offset", "끝 offset", "밀린 수"), rows);
        } catch (Exception e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    private static JdbcTemplate jdbc(String url, String username, String password) {
        return new JdbcTemplate(DataSourceBuilder.create().url(url).username(username).password(password).build());
    }

    record Section(String title, String kind, String address, List<Grid> grids, String error) {
    }

    // 테이블 하나: 이름, 전체 행 수, 컬럼 이름, 보이는 줄
    record Grid(String name, long count, List<String> columns, List<List<Cell>> rows) {
    }

    // 컬럼 하나: 보이는 글자(줄인 것), 전체 글자, NULL 인지
    record Cell(String text, String full, boolean isNull) {

        static Cell of(Object value) {
            if (value == null) {
                return new Cell("NULL", "", true);
            }
            String full = String.valueOf(value);
            String text = full.length() > CELL_MAX ? full.substring(0, CELL_MAX) + "…" : full;
            return new Cell(text, full, false);
        }
    }
}
