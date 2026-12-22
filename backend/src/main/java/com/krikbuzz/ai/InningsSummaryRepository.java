package com.krikbuzz.ai;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InningsSummaryRepository extends JpaRepository<InningsSummaryEntity, String> {

    boolean existsByMatchIdAndCycleAndInnings(String matchId, int cycle, int innings);

    List<InningsSummaryEntity> findByMatchIdAndCycleOrderByInningsAsc(String matchId, int cycle);
}
