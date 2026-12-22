import { Sparkles, Trophy } from 'lucide-react';
import type { BallEvent, InningsSummary } from '../types';
import { chipLabel } from './Scoreboard';

interface BallFeedProps {
  balls: BallEvent[];
  summaries: InningsSummary[];
  loading: boolean;
}

function badgeClass(ball: BallEvent): string {
  if (ball.isWicket) return 'bg-white text-black ring-2 ring-neutral-500';
  if (ball.extraType === 'WIDE' || ball.extraType === 'NO_BALL')
    return 'bg-neutral-900 text-neutral-200 ring-1 ring-neutral-500';
  if (ball.runsBatter === 6) return 'bg-white text-black';
  if (ball.runsBatter === 4) return 'bg-neutral-300 text-black';
  if (ball.runs === 0) return 'bg-neutral-950 text-neutral-500 ring-1 ring-neutral-800';
  return 'bg-neutral-800 text-neutral-100';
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
              className="rounded-2xl border border-neutral-700 bg-neutral-900 p-4"
            >
              <div className="mb-2 flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-neutral-300">
                <Trophy className="h-4 w-4 text-white" />
                <span>Innings {sum.innings} AI Summary · 3 Highlights</span>
              </div>
              <ul className="space-y-1.5 text-sm text-neutral-100">
                {sum.highlights.map((h, i) => (
                  <li key={i} className="flex gap-2">
                    <span className="font-bold text-neutral-400">{i + 1}.</span>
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
            <div key={i} className="h-20 animate-pulse rounded-2xl border border-neutral-800 bg-neutral-950" />
          ))}
        </div>
      ) : ordered.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-neutral-800 bg-neutral-950 p-8 text-center">
          <p className="text-sm font-medium text-neutral-300">No deliveries yet</p>
          <p className="mt-1 text-xs text-neutral-500">Live balls appear automatically every ~2.5 seconds.</p>
        </div>
      ) : (
        <ul className="space-y-2.5" aria-label="Ball-by-ball commentary feed">
          {ordered.map((ball) => (
            <li
              key={ball.seq}
              className={`rounded-2xl border p-3.5 transition ${
                ball.isWicket
                  ? 'border-neutral-500 bg-neutral-900'
                  : ball.runsBatter >= 4
                  ? 'border-neutral-700 bg-neutral-900/90'
                  : 'border-neutral-800 bg-neutral-950'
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
                  <span className="mt-1 tabular-nums text-[11px] font-medium text-neutral-500">
                    {ball.over - 1}.{ball.ballInOver}
                  </span>
                </div>

                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center justify-between gap-1 text-xs">
                    <span className="font-semibold text-white">
                      {ball.bowler} to {ball.batter}
                    </span>
                    <span className="tabular-nums text-neutral-500">
                      {ball.scoreboard.runs}/{ball.scoreboard.wickets} · #{ball.seq}
                    </span>
                  </div>

                  {ball.commentary ? (
                    <p className="mt-1 text-sm leading-relaxed text-neutral-200">{ball.commentary}</p>
                  ) : (
                    <p className="mt-1 flex items-center gap-1.5 text-xs italic text-neutral-500">
                      <Sparkles className="h-3.5 w-3.5 text-neutral-500" />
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
