package com.krikbuzz.chat;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, String> {

    List<ChatMessageEntity> findByMatchIdOrderByCreatedAtDesc(String matchId, Pageable pageable);
}
