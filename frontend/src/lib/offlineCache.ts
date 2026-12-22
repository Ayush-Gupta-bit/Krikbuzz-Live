import type { BallEvent, InningsSummary, LeaderboardEntry, MatchSummary } from '../types';

const MAX_CACHED_BALLS = 120;

export interface CachedMatchState {
  match: MatchSummary | null;
  balls: BallEvent[];
  leaderboard: LeaderboardEntry[];
  summaries: InningsSummary[];
  lastSeq: number;
  updatedAt: string;
}

function keyFor(matchId: string) {
  return `krikbuzz_cache_${matchId}`;
}

export function loadCachedMatch(matchId: string): CachedMatchState | null {
  try {
    const raw = localStorage.getItem(keyFor(matchId));
    if (!raw) return null;
    return JSON.parse(raw) as CachedMatchState;
  } catch {
    return null;
  }
}

export function saveCachedMatch(matchId: string, state: Omit<CachedMatchState, 'updatedAt'>) {
  try {
    const trimmed: CachedMatchState = {
      ...state,
      balls: state.balls.slice(-MAX_CACHED_BALLS),
      updatedAt: new Date().toISOString(),
    };
    localStorage.setItem(keyFor(matchId), JSON.stringify(trimmed));
  } catch {
    // Ignore storage quota errors
  }
}
