package com.brunosong.tablelink.database.secret;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class FileSecretStoreTest {

    // 확인하는 것: 특수 문자가 든 비밀번호를 Connect 와 같은 방식(Properties.load)으로 읽으면 그대로 나온다
    @Test
    void 특수_문자가_든_비밀번호도_그대로_읽힌다(@TempDir Path dir) throws IOException {
        // 준비 : 임시 폴더를 비밀 폴더로 쓴다. properties 파일에서 뜻이 있는 = : # \ 를 섞는다.
        FileSecretStore store = new FileSecretStore(dir);
        String password = "p=a:ss#1\\";

        // 실행
        store.putPassword(7L, password);

        // 확인 : Connect 의 FileConfigProvider 처럼 읽으면 넣은 값과 같다.
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(dir.resolve("db-7.properties"))) {
            properties.load(reader);
        }
        assertEquals(password, properties.getProperty("password"));
    }
}