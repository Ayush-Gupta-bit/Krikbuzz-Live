import { Sparkles, Trophy } from 'lucide-react';
import type { BallEvent, InningsSummary } from '../types';
import { chipLabel } from './Scoreboard';

interface BallFeedProps {
  balls: BallEvent[];
  summaries: InningsSummary[];
  loading: boolean;
}

function badgeClass(ball: BallEvent): string {
  if (ball.isWicket) return 'bg-red-500 text-white';
  if (ball.extraType === 'WIDE' || ball.extraType === 'NO_BALL') return 'bg-amber-500/20 text-amber-300 ring-1 ring-amber-500/40';
  if (ball.runsBatter === 6) return 'bg-violet-500 text-white';
  if (ball.runsBatter === 4) return 'bg-amber-400 text-slate-950';
  if (ball.runs === 0) return 'bg-slate-800 text-slate-300';
  return 'bg-emerald-500/20 text-emerald-300';
}

export function BallFeed({ balls, summaries, loading }: BallFeedProps) {
  const ordered = [...balls].reverse();

  return (
    <div className="space-y-4">
      {summaries.length > 0 && (
        <div className="space-y-3">
          {summaries.map((sum) => (
            <article
              key={`${sum.cycle}-${sum.innings}`}
              className="rounded-2xl border border-amber-500/30 bg-amber-500/10 p-4"
            >
              <div className="mb-2 flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-amber-300">
                <Trophy className="h-4 w-4" />
                <span>Innings {sum.innings} AI Summary · 3 Highlights</span>
              </div>
              <ul className="space-y-1.5 text-sm text-slate-100">
                {sum.highlights.map((h, i) => (
                  <li key={i} className="flex gap-2">
                    <span className="font-bold text-amber-300">{i + 1}.</span>
                    <span>{h}</span>
                  </li>
                ))}
              </ul>
            </article>
          ))}
        </div>
      )}

      {loading && ordered.length === 0 ? (
        <div className="space-y-3">
          {Array.from({ length: 4 }).map((_, i) => (
            <div key={i} className="h-20 animate-pulse rounded-2xl border border-slate-800 bg-slate-900" />
          ))}
        </div>
      ) : ordered.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-800 bg-slate-900/50 p-8 text-center">
          <p className="text-sm font-medium text-slate-300">No deliveries yet</p>
          <p className="mt-1 text-xs text-slate-500">Live balls appear automatically every ~2.5 seconds.</p>
        </div>
      ) : (
        <ul className="space-y-2.5" aria-label="Ball-by-ball commentary feed">
          {ordered.map((ball) => (
            <li
              key={ball.seq}
              className={`rounded-2xl border p-3.5 transition ${
                ball.isWicket
                  ? 'border-red-500/40 bg-red-950/25'
                  : ball.runsBatter >= 4
                  ? 'border-amber-500/30 bg-slate-900'
                  : 'border-slate-800 bg-slate-900/80'
              }`}
            >
              <div className="flex items-start gap-3">
                <div className="flex w-11 shrink-0 flex-col items-center">
                  <span
                    className={`inline-flex h-9 min-w-9 items-center justify-center rounded-full px-2 text-xs font-extrabold tabular-nums ${badgeClass(
                      ball
                    )}`}
                  >
                    {chipLabel(ball)}
                  </span>
                  <span className="mt-1 tabular-nums text-[11px] font-medium text-slate-400">
                    {ball.over - 1}.{ball.ballInOver}
                  </span>
                </div>

                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center justify-between gap-1 text-xs">
                    <span className="font-semibold text-white">
                      {ball.bowler} to {ball.batter}
                    </span>
                    <span className="tabular-nums text-slate-400">
                      {ball.scoreboard.runs}/{ball.scoreboard.wickets} · #{ball.seq}
                    </span>
                  </div>

                  {ball.commentary ? (
                    <p className="mt-1 text-sm leading-relaxed text-slate-200">{ball.commentary}</p>
                  ) : (
                    <p className="mt-1 flex items-center gap-1.5 text-xs italic text-slate-500">
                      <Sparkles className="h-3.5 w-3.5 text-emerald-500/70" />
                      Generating commentary…
                    </p>
                  )}
                </div>
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
