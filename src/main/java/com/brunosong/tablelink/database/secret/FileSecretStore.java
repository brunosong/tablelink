package com.brunosong.tablelink.database.secret;

import com.brunosong.tablelink.database.application.port.out.SecretStore;
import com.brunosong.tablelink.database.domain.SecretNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

// 비밀번호를 db-{id}.properties 파일에 password=... 로 둔다
// Connect 의 FileConfigProvider 가 ${file:/secrets/db-{id}.properties:password} 로 읽는다
@Component
class FileSecretStore implements SecretStore {

    private final Path dir;

    FileSecretStore(@Value("${tablelink.secrets.dir}") Path dir) {
        this.dir = dir;
    }

    @Override
    public void putPassword(Long databaseId, String password) {
        // Properties 로 쓴다. 비밀번호에 = : # \ 가 있어도 Connect 가 읽을 때 그대로 돌아온다
        Properties properties = new Properties();
        properties.setProperty("password", password);
        try {
            Files.createDirectories(dir);
            try (Writer writer = Files.newBufferedWriter(dir.resolve("db-" + databaseId + ".properties"))) {
                properties.store(writer, null);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("비밀번호를 쓰지 못했다: db-" + databaseId, e);
        }
    }

    @Override
    public String connectReference(Long databaseId) {
        // compose 가 이 폴더를 Connect 의 /secrets 로 연결한다. FileConfigProvider 가 파일의 password 값을 읽는다
        return "${file:/secrets/db-" + databaseId + ".properties:password}";
    }

    @Override
    public String password(Long databaseId) {
        Path file = dir.resolve("db-" + databaseId + ".properties");
        if (!Files.exists(file)) {
            throw new SecretNotFoundException("비밀번호를 찾을 수 없다: db-" + databaseId + ". DB 를 다시 등록한다");
        }
        // 쓸 때와 같은 Properties 로 읽는다. Connect 도 이렇게 읽는다
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("비밀번호를 읽지 못했다: db-" + databaseId, e);
        }
        return properties.getProperty("password");
    }
}
