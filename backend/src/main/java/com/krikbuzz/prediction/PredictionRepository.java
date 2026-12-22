package com.krikbuzz.prediction;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionRepository extends JpaRepository<PredictionEntity, String> {

    boolean existsByMatchIdAndCycleAndUserIdAndInningsAndOverNumber(
            String matchId, int cycle, String userId, int innings, int overNumber);

    List<PredictionEntity> findByMatchIdAndCycleAndInningsAndOverNumberAndStatus(
            String matchId, int cycle, int innings, int overNumber, String status);

    List<PredictionEntity> findByMatchIdAndCycle(String matchId, int cycle);

    List<PredictionEntity> findByMatchIdAndCycleAndUserIdOrderByInningsAscOverNumberAsc(
            String matchId, int cycle, String userId);
}
