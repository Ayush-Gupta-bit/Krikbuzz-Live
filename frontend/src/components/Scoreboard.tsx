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
  if (ball.isWicket) return 'bg-red-500 text-white border-red-400';
  if (ball.extraType === 'WIDE' || ball.extraType === 'NO_BALL')
    return 'bg-slate-700 text-amber-300 border-amber-500/40';
  if (ball.runsBatter === 6) return 'bg-violet-500 text-white border-violet-300';
  if (ball.runsBatter === 4) return 'bg-amber-400 text-slate-950 border-amber-200';
  if (ball.runs === 0) return 'bg-slate-800 text-slate-400 border-slate-700';
  return 'bg-emerald-500/20 text-emerald-300 border-emerald-500/40';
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
      <section className="rounded-2xl border border-slate-800 bg-slate-900/90 p-5 animate-pulse">
        <div className="mb-3 h-4 w-40 rounded bg-slate-800" />
        <div className="mb-4 h-12 w-48 rounded bg-slate-800" />
        <div className="flex gap-2">
          {Array.from({ length: 6 }).map((_, i) => (
            <div key={i} className="h-8 w-8 rounded-full bg-slate-800" />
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
      className={`rounded-2xl border bg-gradient-to-br from-slate-900 via-slate-900 to-pitch-900 p-4 shadow-xl sm:p-6 ${
        wicketFlash ? 'border-red-500 wicket-flash' : 'border-slate-800'
      }`}
    >
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <span className="rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-semibold text-emerald-300">
            {match.status.replace('_', ' ')}
          </span>
          <span className="text-xs font-medium text-slate-400">
            Innings {match.currentInnings} · Cycle {match.cycle}
          </span>
        </div>
        <span className="text-xs font-medium text-slate-400">{match.title}</span>
      </div>

      {wicketFlash && (
        <div
          role="alert"
          className="mb-3 flex items-center gap-2 rounded-xl border border-red-500/50 bg-red-500/15 px-3 py-2 text-sm font-semibold text-red-200"
        >
          <AlertTriangle className="h-4 w-4 shrink-0 text-red-400" />
          <span>
            WICKET! {wicketFlash.dismissedPlayer ?? wicketFlash.batter} ({wicketFlash.wicketType ?? 'out'} b{' '}
            {wicketFlash.bowler})
          </span>
        </div>
      )}

      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-emerald-400">
            {match.battingTeam} Batting
          </p>
          <div className="mt-0.5 flex items-baseline gap-3">
            <span className="tabular-nums text-4xl font-extrabold tracking-tight text-white sm:text-5xl">
              {match.runs}/{match.wickets}
            </span>
            <span className="tabular-nums text-lg font-medium text-slate-300 sm:text-xl">
              ({match.overs} / {match.totalOvers} ov)
            </span>
          </div>
        </div>

        <div className="flex items-center gap-5">
          <div className="text-right">
            <p className="text-[11px] uppercase tracking-wider text-slate-400">Run Rate</p>
            <p className="tabular-nums text-xl font-bold text-white">{match.runRate.toFixed(2)}</p>
          </div>
          {match.targetRuns !== null && (
            <div className="text-right">
              <p className="text-[11px] uppercase tracking-wider text-slate-400">Target</p>
              <p className="tabular-nums text-xl font-bold text-amber-300">{match.targetRuns}</p>
            </div>
          )}
        </div>
      </div>

      {runsNeeded !== null && match.status === 'LIVE' && (
        <p className="mt-2 text-sm font-medium text-amber-200">
          {match.battingTeam} need <span className="tabular-nums font-bold">{runsNeeded}</span> more run
          {runsNeeded === 1 ? '' : 's'} to win.
        </p>
      )}
      {match.matchResult && (
        <p className="mt-2 rounded-lg bg-emerald-500/15 px-3 py-1.5 text-sm font-semibold text-emerald-200">
          {match.matchResult}
        </p>
      )}

      <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-slate-800/80 pt-3">
        <div className="flex flex-wrap gap-x-5 gap-y-1 text-xs text-slate-300">
          {match.striker && (
            <span>
              Batter: <strong className="text-white">{match.striker}*</strong>
            </span>
          )}
          {match.nonStriker && (
            <span>
              Partner: <strong className="text-slate-200">{match.nonStriker}</strong>
            </span>
          )}
          {match.currentBowler && (
            <span>
              Bowler: <strong className="text-emerald-300">{match.currentBowler}</strong>
            </span>
          )}
        </div>

        <div className="flex items-center gap-1.5" aria-label="Last 6 deliveries">
          {lastSix.length === 0 ? (
            <span className="text-xs text-slate-500">Waiting for first ball…</span>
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
        <div className="mt-3 flex flex-wrap items-center gap-2 border-t border-slate-800/80 pt-3">
          <span className="flex items-center gap-1 text-[11px] font-semibold uppercase tracking-wider text-amber-300">
            <Zap className="h-3.5 w-3.5" /> Admin Bowl:
          </span>
          {['0', '1', '4', '6', 'W', 'WD', 'NB'].map((outcome) => (
            <button
              key={outcome}
              type="button"
              disabled={simBusy}
              onClick={() => onSimulate(outcome)}
              className="rounded-lg border border-slate-700 bg-slate-800 px-2.5 py-1 text-xs font-bold text-white transition hover:border-emerald-500 hover:bg-slate-700 disabled:opacity-50"
            >
              {outcome}
            </button>
          ))}
        </div>
      )}
    </section>
  );
}
