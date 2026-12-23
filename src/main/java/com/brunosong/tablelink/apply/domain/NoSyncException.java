package com.brunosong.tablelink.apply.domain;

// 원본 테이블에 맞는 동기화가 없어 반영할 곳을 모른다. 다시 해도 같으므로 거절로 남긴다 (B2-5)
// 동기화를 지웠는데 커넥터가 아직 변경을 보내는 경우다
public class NoSyncException extends RuntimeException {

    public NoSyncException(Long syncId) {
        super("동기화 " + syncId + " 가 없다");
    }

    public NoSyncException(String sourceTable) {
        super("원본 테이블 " + sourceTable + " 에 동기화가 없다");
    }

}
