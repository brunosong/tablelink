package com.brunosong.tablelink.database.secret;

import com.brunosong.tablelink.database.domain.SecretNotFoundException;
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

    // 확인하는 것: 비밀번호 파일이 없으면 빈 값 대신 예외가 난다. 빈 값으로 붙으면 "비밀번호 틀림"으로 보여 원인을 가린다
    @Test
    void 비밀번호_파일이_없으면_예외가_난다(@TempDir Path dir) {
        // 준비 : 아무 파일도 쓰지 않은 빈 폴더
        FileSecretStore store = new FileSecretStore(dir);

        // 실행 + 확인 : 없는 id 를 읽으면 예외
        assertThrows(SecretNotFoundException.class, () -> store.password(7L));
    }
}
