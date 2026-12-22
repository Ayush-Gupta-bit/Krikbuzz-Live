import { useCallback, useEffect, useRef, useState } from 'react';
import { api } from '../lib/api';
import { loadCachedMatch, saveCachedMatch } from '../lib/offlineCache';
import type {
  BallEvent,
  ChatMessage,
  ConnectionState,
  InningsSummary,
  LeaderboardEntry,
  MatchSummary,
} from '../types';

function wsBaseUrl() {
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${proto}//${window.location.host}/ws`;
}

export function useLiveMatch(matchId: string) {
  const cached = loadCachedMatch(matchId);

  const [match, setMatch] = useState<MatchSummary | null>(cached?.match ?? null);
  const [balls, setBalls] = useState<BallEvent[]>(cached?.balls ?? []);
  const [leaderboard, setLeaderboard] = useState<LeaderboardEntry[]>(cached?.leaderboard ?? []);
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>([]);
  const [summaries, setSummaries] = useState<InningsSummary[]>(cached?.summaries ?? []);
  const [connectionState, setConnectionState] = useState<ConnectionState>(
    navigator.onLine ? 'connecting' : 'offline'
  );
  const [loading, setLoading] = useState<boolean>(!cached?.match);
  const [error, setError] = useState<string | null>(null);
  const [wicketFlash, setWicketFlash] = useState<BallEvent | null>(null);

  const lastSeqRef = useRef<number>(cached?.lastSeq ?? 0);
  const seenSeqsRef = useRef<Set<number>>(new Set((cached?.balls ?? []).map((b) => b.seq)));
  const reconnectAttemptRef = useRef<number>(0);
  const wicketTimerRef = useRef<number | null>(null);

  const persistSnapshot = useCallback(
    (
      nextMatch: MatchSummary | null,
      nextBalls: BallEvent[],
      nextLb: LeaderboardEntry[],
      nextSummaries: InningsSummary[]
    ) => {
      saveCachedMatch(matchId, {
        match: nextMatch,
        balls: nextBalls,
        leaderboard: nextLb,
        summaries: nextSummaries,
        lastSeq: lastSeqRef.current,
      });
    },
    [matchId]
  );

  // Sync initial REST data (scorecard, leaderboard, chat, summaries)
  const refreshMetadata = useCallback(async (): Promise<MatchSummary | null> => {
    try {
      const [m, lb, chat, sums] = await Promise.all([
        api.getMatch(matchId),
        api.getLeaderboard(matchId),
        api.getChatHistory(matchId, 50),
        api.getSummaries(matchId),
      ]);
      setMatch(m);
      setLeaderboard(lb.leaderboard);
      setChatMessages(chat.messages);
      setSummaries(sums.summaries);
      setError(null);
      setLoading(false);
      return m;
    } catch (err) {
      setLoading(false);
      if (!navigator.onLine) {
        setConnectionState('offline');
      } else {
        setError(err instanceof Error ? err.message : 'Unable to reach server');
      }
      return null;
    }
  }, [matchId]);

  // Persist snapshot for offline PWA viewing
  useEffect(() => {
    if (match || balls.length > 0) {
      persistSnapshot(match, balls, leaderboard, summaries);
    }
  }, [match, balls, leaderboard, summaries, persistSnapshot]);

  // WebSocket lifecycle with replay-on-reconnect (?since=<lastSeq>)
  useEffect(() => {
    let closedByEffect = false;
    let ws: WebSocket | null = null;
    let reconnectTimer: number | null = null;
    let pingTimer: number | null = null;

    const connect = () => {
      if (closedByEffect) return;
      if (!navigator.onLine) {
        setConnectionState('offline');
        return;
      }

      setConnectionState(reconnectAttemptRef.current === 0 ? 'connecting' : 'reconnecting');
      const since = lastSeqRef.current;
      ws = new WebSocket(`${wsBaseUrl()}?matchId=${encodeURIComponent(matchId)}&since=${since}`);

      ws.onopen = () => {
        if (closedByEffect) return;
        reconnectAttemptRef.current = 0;
        setConnectionState('live');
        setError(null);
        // Periodic app-level keepalive
        pingTimer = window.setInterval(() => {
          if (ws && ws.readyState === WebSocket.OPEN) {
            ws.send(JSON.stringify({ type: 'ping' }));
          }
        }, 20000);
      };

      ws.onmessage = (event) => {
        try {
          const data = JSON.parse(event.data);
          if (data.type === 'ball') {
            const ball = data as BallEvent;
            if (seenSeqsRef.current.has(ball.seq)) {
              return;
            }
            seenSeqsRef.current.add(ball.seq);
            if (ball.seq > lastSeqRef.current) {
              lastSeqRef.current = ball.seq;
            }

            setBalls((prev) => {
              const merged = [...prev, ball].sort((a, b) => a.seq - b.seq);
              return merged.slice(-150);
            });

            setMatch((prev) => {
              const base: MatchSummary = prev ?? {
                id: ball.matchId,
                title: `${ball.scoreboard.battingTeam} Live Match`,
                teamA: 'IND',
                teamB: 'AUS',
                battingTeam: ball.scoreboard.battingTeam,
                status: ball.scoreboard.status,
                cycle: ball.cycle,
                currentInnings: ball.innings,
                totalOvers: 20,
                targetRuns: ball.scoreboard.targetRuns,
                lastSeq: ball.seq,
                runs: ball.scoreboard.runs,
                wickets: ball.scoreboard.wickets,
                legalBalls: ball.scoreboard.legalBalls,
                overs: ball.scoreboard.overs,
                runRate: ball.scoreboard.runRate,
                striker: ball.batter,
                nonStriker: null,
                currentBowler: ball.bowler,
                matchResult: null,
              };
              return {
                ...base,
                cycle: ball.cycle,
                currentInnings: ball.innings,
                battingTeam: ball.scoreboard.battingTeam,
                status: ball.scoreboard.status,
                targetRuns: ball.scoreboard.targetRuns,
                lastSeq: Math.max(base.lastSeq, ball.seq),
                runs: ball.scoreboard.runs,
                wickets: ball.scoreboard.wickets,
                legalBalls: ball.scoreboard.legalBalls,
                overs: ball.scoreboard.overs,
                runRate: ball.scoreboard.runRate,
                striker: ball.batter,
                currentBowler: ball.bowler,
              };
            });

            if (ball.isWicket) {
              setWicketFlash(ball);
              if (wicketTimerRef.current) {
                window.clearTimeout(wicketTimerRef.current);
              }
              wicketTimerRef.current = window.setTimeout(() => setWicketFlash(null), 5000);
            }
          } else if (data.type === 'commentary') {
            setBalls((prev) =>
              prev.map((b) => (b.seq === data.seq ? { ...b, commentary: data.commentary } : b))
            );
          } else if (data.type === 'leaderboard') {
            setLeaderboard(data.leaderboard ?? []);
          } else if (data.type === 'chat') {
            const msg = data as ChatMessage;
            setChatMessages((prev) => {
              if (prev.some((m) => m.id === msg.id)) return prev;
              return [...prev, msg].slice(-100);
            });
          } else if (data.type === 'innings_summary') {
            const sum = data as InningsSummary;
            setSummaries((prev) => {
              const filtered = prev.filter(
                (s) => !(s.cycle === sum.cycle && s.innings === sum.innings)
              );
              return [...filtered, sum].sort((a, b) => a.innings - b.innings);
            });
          }
        } catch {
          // Ignore malformed WS frame
        }
      };

      ws.onclose = () => {
        if (pingTimer) {
          window.clearInterval(pingTimer);
          pingTimer = null;
        }
        if (closedByEffect) return;
        setConnectionState(navigator.onLine ? 'reconnecting' : 'offline');
        const jitter = Math.random() * 400;
        const delay = Math.min(1000 * Math.pow(1.6, reconnectAttemptRef.current) + jitter, 10000);
        reconnectAttemptRef.current += 1;
        reconnectTimer = window.setTimeout(connect, delay);
      };

      ws.onerror = () => {
        ws?.close();
      };
    };

    const bootstrap = async () => {
      const m = await refreshMetadata();
      if (closedByEffect) return;
      // On a fresh device (no cached lastSeq), start from the last 30 deliveries instead of
      // downloading hundreds of old demo balls. Reconnecting devices still replay every missed ball.
      if (lastSeqRef.current === 0 && m && m.lastSeq > 30) {
        lastSeqRef.current = m.lastSeq - 30;
      }
      connect();
    };

    const handleOnline = () => {
      reconnectAttemptRef.current = 0;
      void refreshMetadata();
      if (!ws || ws.readyState === WebSocket.CLOSED) {
        connect();
      }
    };
    const handleOffline = () => {
      setConnectionState('offline');
    };

    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    void bootstrap();

    return () => {
      closedByEffect = true;
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
      if (pingTimer) window.clearInterval(pingTimer);
      if (reconnectTimer) window.clearTimeout(reconnectTimer);
      if (wicketTimerRef.current) window.clearTimeout(wicketTimerRef.current);
      ws?.close();
    };
  }, [matchId, refreshMetadata]);

  return {
    match,
    balls,
    leaderboard,
    chatMessages,
    summaries,
    connectionState,
    loading,
    error,
    wicketFlash,
    refreshMetadata,
  };
}
