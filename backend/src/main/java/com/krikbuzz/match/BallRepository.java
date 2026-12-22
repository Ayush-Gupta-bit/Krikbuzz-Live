package com.krikbuzz.match;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BallRepository extends JpaRepository<BallEntity, Long> {

    List<BallEntity> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, int since);

    List<BallEntity> findByMatchIdAndCycleOrderBySeqAsc(String matchId, int cycle);

    List<BallEntity> findByMatchIdAndCycleAndInningsOrderBySeqAsc(String matchId, int cycle, int innings);

    List<BallEntity> findByMatchIdAndCycleAndInningsAndOverNumberOrderBySeqAsc(
            String matchId, int cycle, int innings, int overNumber);

    Optional<BallEntity> findByMatchIdAndSeq(String matchId, int seq);

    boolean existsByMatchIdAndCycleAndInningsAndOverNumber(
            String matchId, int cycle, int innings, int overNumber);
}
