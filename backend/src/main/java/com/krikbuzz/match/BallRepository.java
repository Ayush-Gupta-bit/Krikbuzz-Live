package com.krikbuzz.match;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BallRepository extends JpaRepository<BallEntity, Long> {

    List<BallEntity> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, int since);

    List<BallEntity> findByMatchIdAndCycleAndInningsAndOverNumberOrderBySeqAsc(
            String matchId, int cycle, int innings, int overNumber);

    boolean existsByMatchIdAndCycleAndInningsAndOverNumber(
            String matchId, int cycle, int innings, int overNumber);
}
