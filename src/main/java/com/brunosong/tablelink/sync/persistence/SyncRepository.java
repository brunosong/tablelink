package com.brunosong.tablelink.sync.persistence;

import com.brunosong.tablelink.sync.domain.Sync;
import org.springframework.data.jpa.repository.JpaRepository;

// Spring Data 는 스프링이라 domain 에 두지 않는다
public interface SyncRepository extends JpaRepository<Sync, Long> {
}
