import { AlertTriangle, Zap } from 'lucide-react';
import type { BallEvent, MatchSummary } from '../types';

interface ScoreboardProps {
  match: MatchSummary | null;
  recentBalls: BallEvent[];
  loading: boolean;
  wicketFlash: BallEvent | null;
  isAdmin: boolean;
  onSimulate?: (outcome?: string) => void;
  simBusy?: boolean;
}

function chipStyle(ball: BallEvent): string {
  if (ball.isWicket) return 'bg-neutral-100 text-black border-white ring-2 ring-neutral-500';
  if (ball.extraType === 'WIDE' || ball.extraType === 'NO_BALL')
    return 'bg-neutral-900 text-neutral-200 border-neutral-500 border-dashed';
  if (ball.runsBatter === 6) return 'bg-white text-black border-white';
  if (ball.runsBatter === 4) return 'bg-neutral-300 text-black border-neutral-200';
  if (ball.runs === 0) return 'bg-neutral-950 text-neutral-500 border-neutral-800';
  return 'bg-neutral-800 text-neutral-100 border-neutral-700';
}

export function chipLabel(ball: BallEvent): string {
  if (ball.isWicket) return 'W';
  if (ball.extraType === 'WIDE') return `${ball.runsExtras}wd`;
  if (ball.extraType === 'NO_BALL') return `${ball.runs}nb`;
  if (ball.extraType === 'BYE') return `${ball.runsExtras}b`;
  if (ball.extraType === 'LEG_BYE') return `${ball.runsExtras}lb`;
  return String(ball.runsBatter);
}

export function Scoreboard({
  match,
  recentBalls,
  loading,
  wicketFlash,
  isAdmin,
  onSimulate,
  simBusy,
}: ScoreboardProps) {
  if (loading && !match) {
    return (
      <section className="animate-pulse rounded-2xl border border-neutral-800 bg-neutral-950 p-5">
        <div className="mb-3 h-4 w-40 rounded bg-neutral-800" />
        <div className="mb-4 h-12 w-48 rounded bg-neutral-800" />
        <div className="flex gap-2">
          {Array.from({ length: 6 }).map((_, i) => (
            <div key={i} className="h-8 w-8 rounded-full bg-neutral-800" />
          ))}
        </div>
      </section>
    );
  }

  if (!match) {
    return null;
  }

  const lastSix = recentBalls.slice(-6);
  const runsNeeded =
    match.currentInnings === 2 && match.targetRuns !== null
      ? Math.max(0, match.targetRuns - match.runs)
      : null;

  return (
    <section
      aria-live="polite"
      aria-label="Live match scoreboard"
      className={`rounded-2xl border bg-gradient-to-br from-neutral-900 via-neutral-950 to-black p-4 shadow-2xl sm:p-6 ${
        wicketFlash ? 'border-white wicket-flash' : 'border-neutral-800'
      }`}
    >
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <span className="rounded-full border border-neutral-700 bg-neutral-900 px-2.5 py-0.5 text-xs font-semibold text-neutral-200">
            {match.status.replace('_', ' ')}
          </span>
          <span className="text-xs font-medium text-neutral-400">
            Innings {match.currentInnings} · Cycle {match.cycle}
          </span>
        </div>
        <span className="text-xs font-medium text-neutral-400">{match.title}</span>
      </div>

      {wicketFlash && (
        <div
          role="alert"
          className="mb-3 flex items-center gap-2 rounded-xl border border-white bg-white px-3 py-2 text-sm font-bold text-black"
        >
          <AlertTriangle className="h-4 w-4 shrink-0" />
          <span>
            WICKET! {wicketFlash.dismissedPlayer ?? wicketFlash.batter} ({wicketFlash.wicketType ?? 'out'} b{' '}
            {wicketFlash.bowler})
          </span>
        </div>
      )}

      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-neutral-400">
            {match.battingTeam} Batting
          </p>
          <div className="mt-0.5 flex items-baseline gap-3">
            <span className="tabular-nums text-4xl font-extrabold tracking-tight text-white sm:text-5xl">
              {match.runs}/{match.wickets}
            </span>
            <span className="tabular-nums text-lg font-medium text-neutral-400 sm:text-xl">
              ({match.overs} / {match.totalOvers} ov)
            </span>
          </div>
        </div>

        <div className="flex items-center gap-5">
          <div className="text-right">
            <p className="text-[11px] uppercase tracking-wider text-neutral-500">Run Rate</p>
            <p className="tabular-nums text-xl font-bold text-white">{match.runRate.toFixed(2)}</p>
          </div>
          {match.targetRuns !== null && (
            <div className="text-right">
              <p className="text-[11px] uppercase tracking-wider text-neutral-500">Target</p>
              <p className="tabular-nums text-xl font-bold text-neutral-200">{match.targetRuns}</p>
            </div>
          )}
        </div>
      </div>

      {runsNeeded !== null && match.status === 'LIVE' && (
        <p className="mt-2 text-sm font-medium text-neutral-300">
          {match.battingTeam} need <span className="tabular-nums font-bold text-white">{runsNeeded}</span> more run
          {runsNeeded === 1 ? '' : 's'} to win.
        </p>
      )}
      {match.matchResult && (
        <p className="mt-2 rounded-lg border border-neutral-700 bg-neutral-900 px-3 py-1.5 text-sm font-semibold text-white">
          {match.matchResult}
        </p>
      )}

      <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-neutral-800 pt-3">
        <div className="flex flex-wrap gap-x-5 gap-y-1 text-xs text-neutral-400">
          {match.striker && (
            <span>
              Batter: <strong className="text-white">{match.striker}*</strong>
            </span>
          )}
          {match.nonStriker && (
            <span>
              Partner: <strong className="text-neutral-200">{match.nonStriker}</strong>
            </span>
          )}
          {match.currentBowler && (
            <span>
              Bowler: <strong className="text-neutral-200">{match.currentBowler}</strong>
            </span>
          )}
        </div>

        <div className="flex items-center gap-1.5" aria-label="Last 6 deliveries">
          {lastSix.length === 0 ? (
            <span className="text-xs text-neutral-500">Waiting for first ball…</span>
          ) : (
            lastSix.map((b) => (
              <span
                key={b.seq}
                title={`Seq #${b.seq}: ${b.batter} off ${b.bowler}`}
                className={`inline-flex h-8 min-w-8 items-center justify-center rounded-full border px-1.5 text-xs font-bold tabular-nums ${chipStyle(
                  b
                )}`}
              >
                {chipLabel(b)}
              </span>
            ))
          )}
        </div>
      </div>

      {isAdmin && onSimulate && (
        <div className="mt-3 flex flex-wrap items-center gap-2 border-t border-neutral-800 pt-3">
          <span className="flex items-center gap-1 text-[11px] font-semibold uppercase tracking-wider text-neutral-400">
            <Zap className="h-3.5 w-3.5 text-white" /> Admin Bowl:
          </span>
          {['0', '1', '4', '6', 'W', 'WD', 'NB'].map((outcome) => (
            <button
              key={outcome}
              type="button"
              disabled={simBusy}
              onClick={() => onSimulate(outcome)}
              className="rounded-lg border border-neutral-700 bg-neutral-900 px-2.5 py-1 text-xs font-bold text-white transition hover:border-white hover:bg-neutral-800 disabled:opacity-50"
            >
              {outcome}
            </button>
          ))}
        </div>
      )}
    </section>
  );
}
