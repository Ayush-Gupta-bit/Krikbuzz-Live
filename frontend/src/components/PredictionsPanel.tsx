import { useEffect, useState } from 'react';
import { Award, CheckCircle2, Lock, Target } from 'lucide-react';
import { api, ApiClientError } from '../lib/api';
import type { LeaderboardEntry, MatchSummary, PredictionItem, User } from '../types';

const BUCKETS: Array<{ value: '0-5' | '6-10' | '11+'; label: string; hint: string }> = [
  { value: '0-5', label: '0–5 runs', hint: 'Tight over / wicket' },
  { value: '6-10', label: '6–10 runs', hint: 'Steady rotation' },
  { value: '11+', label: '11+ runs', hint: 'Big hitting over' },
];

interface PredictionsPanelProps {
  match: MatchSummary | null;
  leaderboard: LeaderboardEntry[];
  token: string | null;
  user: User | null;
  onRequireAuth: () => void;
}

export function PredictionsPanel({
  match,
  leaderboard,
  token,
  user,
  onRequireAuth,
}: PredictionsPanelProps) {
  const [myPredictions, setMyPredictions] = useState<PredictionItem[]>([]);
  const [busy, setBusy] = useState(false);
  const [statusMsg, setStatusMsg] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);

  useEffect(() => {
    if (!token || !match) {
      setMyPredictions([]);
      return;
    }
    api
      .getMyPredictions(match.id, token)
      .then((res) => setMyPredictions(res.predictions))
      .catch(() => {});
  }, [token, match?.id, match?.cycle, leaderboard.length, match?.legalBalls]);

  const targetInnings =
    match?.status === 'INNINGS_BREAK' ? 2 : match?.currentInnings ?? 1;
  const targetOver =
    match?.status === 'INNINGS_BREAK'
      ? 1
      : match
      ? Math.min(match.totalOvers, Math.floor(match.legalBalls / 6) + 2)
      : 1;

  const alreadyPredicted = myPredictions.find(
    (p) => p.innings === targetInnings && p.over === targetOver
  );

  const canPredict = match && match.status !== 'COMPLETED' && targetOver <= match.totalOvers;

  const submit = async (bucket: '0-5' | '6-10' | '11+') => {
    if (!token || !user) {
      onRequireAuth();
      return;
    }
    if (!match) return;
    setBusy(true);
    setStatusMsg(null);
    try {
      const created = await api.submitPrediction(match.id, token, {
        innings: targetInnings,
        over: targetOver,
        bucket,
      });
      setMyPredictions((prev) => [...prev, created]);
      setStatusMsg({
        kind: 'ok',
        text: `Locked in ${bucket} runs for Innings ${targetInnings}, Over ${targetOver}!`,
      });
    } catch (err) {
      setStatusMsg({
        kind: 'err',
        text: err instanceof ApiClientError ? err.message : 'Prediction failed',
      });
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-4">
      <section className="rounded-2xl border border-neutral-800 bg-neutral-950 p-4">
        <div className="mb-3 flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Target className="h-4 w-4 text-neutral-300" />
            <h2 className="text-sm font-semibold text-white">Predict Next Over</h2>
          </div>
          {canPredict && (
            <span className="rounded-full border border-neutral-700 bg-neutral-900 px-2.5 py-0.5 text-xs font-medium text-neutral-200 tabular-nums">
              Inn {targetInnings} · Over {targetOver}
            </span>
          )}
        </div>
        <p className="mb-3 text-xs text-neutral-400">
          Exact bucket: <strong className="text-white">+10 pts</strong> · Adjacent bucket:{' '}
          <strong className="text-neutral-200">+3 pts</strong> · Locked as soon as the over begins.
        </p>

        {!canPredict ? (
          <div className="rounded-xl border border-neutral-800 bg-black p-4 text-center text-xs text-neutral-500">
            Predictions reopen when the next cycle starts.
          </div>
        ) : alreadyPredicted ? (
          <div className="flex items-center gap-2.5 rounded-xl border border-neutral-600 bg-neutral-900 p-3.5 text-sm text-neutral-100">
            <CheckCircle2 className="h-5 w-5 shrink-0 text-white" />
            <span>
              Your pick for <strong>Over {targetOver}</strong> is locked:{' '}
              <strong className="tabular-nums text-white">{alreadyPredicted.bucket} runs</strong>
            </span>
          </div>
        ) : (
          <div className="grid grid-cols-3 gap-2">
            {BUCKETS.map((b) => (
              <button
                key={b.value}
                type="button"
                disabled={busy}
                onClick={() => submit(b.value)}
                className="flex flex-col items-center rounded-xl border border-neutral-700 bg-black px-2 py-3.5 text-center transition hover:border-white hover:bg-neutral-900 focus:outline-none focus:ring-2 focus:ring-white disabled:opacity-50"
              >
                <span className="tabular-nums text-base font-extrabold text-white">{b.value}</span>
                <span className="mt-0.5 text-[11px] text-neutral-400">{b.hint}</span>
              </button>
            ))}
          </div>
        )}

        {!user && canPredict && (
          <button
            type="button"
            onClick={onRequireAuth}
            className="mt-3 flex w-full items-center justify-center gap-2 rounded-xl border border-neutral-700 bg-neutral-900 py-2 text-xs font-semibold text-neutral-200 transition hover:border-neutral-500 hover:text-white"
          >
            <Lock className="h-3.5 w-3.5" /> Sign in to save your prediction
          </button>
        )}

        {statusMsg && (
          <div
            role="status"
            className={`mt-3 rounded-xl border px-3 py-2 text-xs font-medium ${
              statusMsg.kind === 'ok'
                ? 'border-neutral-600 bg-neutral-900 text-white'
                : 'border-neutral-700 bg-black text-neutral-300'
            }`}
          >
            {statusMsg.text}
          </div>
        )}
      </section>

      {myPredictions.length > 0 && (
        <section className="rounded-2xl border border-neutral-800 bg-neutral-950 p-4">
          <h3 className="mb-2.5 text-xs font-semibold uppercase tracking-wider text-neutral-500">
            Your Picks
          </h3>
          <ul className="space-y-1.5 text-xs">
            {[...myPredictions].reverse().slice(0, 6).map((p) => (
              <li
                key={p.id}
                className="flex items-center justify-between rounded-xl border border-neutral-800 bg-black px-3 py-2"
              >
                <span className="text-neutral-300">
                  Inn {p.innings} · Over {p.over} — <strong className="text-white">{p.bucket}</strong>
                </span>
                {p.status === 'SCORED' ? (
                  <span
                    className={`tabular-nums font-bold ${
                      (p.pointsAwarded ?? 0) === 10
                        ? 'text-white'
                        : (p.pointsAwarded ?? 0) === 3
                        ? 'text-neutral-300'
                        : 'text-neutral-500'
                    }`}
                  >
                    {p.actualRuns} runs · +{p.pointsAwarded} pts
                  </span>
                ) : (
                  <span className="text-neutral-500">Pending</span>
                )}
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="rounded-2xl border border-neutral-800 bg-neutral-950 p-4">
        <div className="mb-3 flex items-center gap-2">
          <Award className="h-4 w-4 text-neutral-300" />
          <h3 className="text-sm font-semibold text-white">Live Leaderboard</h3>
        </div>
        {leaderboard.length === 0 ? (
          <p className="rounded-xl border border-neutral-800 bg-black p-4 text-center text-xs text-neutral-500">
            No predictions yet this cycle. Be the first on the board!
          </p>
        ) : (
          <ol className="space-y-1.5">
            {leaderboard.map((entry) => (
              <li
                key={entry.userId}
                className={`flex items-center justify-between rounded-xl border px-3 py-2.5 text-sm ${
                  user?.id === entry.userId
                    ? 'border-white bg-neutral-900'
                    : 'border-neutral-800 bg-black'
                }`}
              >
                <div className="flex min-w-0 items-center gap-3">
                  <span
                    className={`inline-flex h-6 w-6 shrink-0 items-center justify-center rounded-full text-xs font-extrabold tabular-nums ${
                      entry.rank === 1
                        ? 'bg-white text-black'
                        : 'bg-neutral-800 text-neutral-300'
                    }`}
                  >
                    {entry.rank}
                  </span>
                  <div className="min-w-0">
                    <p className="truncate font-medium text-white">{entry.name}</p>
                    <p className="text-[11px] text-neutral-500">
                      {entry.exactHits} exact · {entry.adjacentHits} adj
                    </p>
                  </div>
                </div>
                <span className="tabular-nums font-extrabold text-white">
                  {entry.points} pts
                </span>
              </li>
            ))}
          </ol>
        )}
      </section>
    </div>
  );
}
