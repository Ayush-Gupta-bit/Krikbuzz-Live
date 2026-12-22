import { useEffect, useState } from 'react';
import {
  Activity,
  LogOut,
  MessageSquare,
  Radio,
  Sparkles,
  Target,
  UserCircle2,
  WifiOff,
} from 'lucide-react';
import { AskMatchPanel } from './components/AskMatchPanel';
import { AuthModal } from './components/AuthModal';
import { BallFeed } from './components/BallFeed';
import { ChatPanel } from './components/ChatPanel';
import { PredictionsPanel } from './components/PredictionsPanel';
import { Scoreboard } from './components/Scoreboard';
import { useLiveMatch } from './hooks/useLiveMatch';
import { api } from './lib/api';
import type { User } from './types';

type Tab = 'feed' | 'predict' | 'chat' | 'ask';

const TOKEN_KEY = 'krikbuzz_token';
const DEMO_MATCH_ID = 'demo';

export default function App() {
  const [tab, setTab] = useState<Tab>('feed');
  const [token, setToken] = useState<string | null>(() => localStorage.getItem(TOKEN_KEY));
  const [user, setUser] = useState<User | null>(null);
  const [authOpen, setAuthOpen] = useState(false);
  const [simBusy, setSimBusy] = useState(false);

  const {
    match,
    balls,
    leaderboard,
    chatMessages,
    summaries,
    connectionState,
    loading,
    error,
    wicketFlash,
  } = useLiveMatch(DEMO_MATCH_ID);

  useEffect(() => {
    if (!token) {
      setUser(null);
      return;
    }
    api
      .me(token)
      .then((res) => setUser(res.user))
      .catch(() => {
        localStorage.removeItem(TOKEN_KEY);
        setToken(null);
        setUser(null);
      });
  }, [token]);

  const handleAuthenticated = (newToken: string, newUser: User) => {
    localStorage.setItem(TOKEN_KEY, newToken);
    setToken(newToken);
    setUser(newUser);
  };

  const handleLogout = () => {
    localStorage.removeItem(TOKEN_KEY);
    setToken(null);
    setUser(null);
  };

  const handleSimulate = async (outcome?: string) => {
    if (!token) return;
    setSimBusy(true);
    try {
      await api.simulateBall(DEMO_MATCH_ID, token, outcome);
    } finally {
      setSimBusy(false);
    }
  };

  const statusBadge = {
    live: { label: 'LIVE', cls: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30', icon: Radio },
    connecting: { label: 'SYNCING', cls: 'bg-slate-800 text-slate-300 border-slate-700', icon: Activity },
    reconnecting: { label: 'RECONNECTING', cls: 'bg-amber-500/15 text-amber-300 border-amber-500/30', icon: Activity },
    offline: { label: 'OFFLINE · CACHED', cls: 'bg-red-500/15 text-red-300 border-red-500/30', icon: WifiOff },
  }[connectionState];
  const StatusIcon = statusBadge.icon;

  return (
    <div className="min-h-screen bg-slate-950 pb-20 lg:pb-8">
      <header className="sticky top-0 z-30 border-b border-slate-800/80 bg-slate-950/90 backdrop-blur-md">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-3 px-4 py-3">
          <div className="flex items-center gap-2.5">
            <img src="/icon.svg" alt="" className="h-8 w-8 rounded-lg" />
            <div>
              <h1 className="text-base font-extrabold leading-none tracking-tight text-white">
                Krikbuzz <span className="text-emerald-400">Live</span>
              </h1>
              <p className="mt-0.5 text-[10px] font-medium uppercase tracking-wider text-slate-400">
                Real-Time Match Centre
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <span
              className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-[11px] font-bold tracking-wide ${statusBadge.cls}`}
            >
              <StatusIcon className={`h-3 w-3 ${connectionState === 'live' ? 'animate-pulse' : ''}`} />
              {statusBadge.label}
            </span>

            {user ? (
              <div className="flex items-center gap-1.5">
                <span className="hidden items-center gap-1.5 rounded-full border border-slate-800 bg-slate-900 px-3 py-1 text-xs text-slate-200 sm:inline-flex">
                  <UserCircle2 className="h-3.5 w-3.5 text-emerald-400" />
                  {user.name}
                  <span className="rounded bg-slate-800 px-1.5 py-0.5 text-[10px] uppercase text-emerald-300">
                    {user.role}
                  </span>
                </span>
                <button
                  type="button"
                  onClick={handleLogout}
                  aria-label="Sign out"
                  className="rounded-full border border-slate-800 bg-slate-900 p-2 text-slate-300 hover:border-slate-700 hover:text-white"
                >
                  <LogOut className="h-4 w-4" />
                </button>
              </div>
            ) : (
              <button
                type="button"
                onClick={() => setAuthOpen(true)}
                className="rounded-full bg-emerald-500 px-3.5 py-1.5 text-xs font-bold text-slate-950 transition hover:bg-emerald-400"
              >
                Sign in
              </button>
            )}
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-6xl space-y-4 px-4 pt-4">
        {error && (
          <div
            role="alert"
            className="rounded-xl border border-amber-500/40 bg-amber-500/10 px-4 py-2.5 text-xs text-amber-200"
          >
            {error} — showing last cached match data if available.
          </div>
        )}

        <Scoreboard
          match={match}
          recentBalls={balls}
          loading={loading}
          wicketFlash={wicketFlash}
          isAdmin={user?.role === 'admin'}
          onSimulate={handleSimulate}
          simBusy={simBusy}
        />

        {/* Desktop 2-column layout */}
        <div className="hidden gap-5 lg:grid lg:grid-cols-12">
          <div className="space-y-4 lg:col-span-7">
            <AskMatchPanel matchId={DEMO_MATCH_ID} />
            <BallFeed balls={balls} summaries={summaries} loading={loading} />
          </div>
          <div className="space-y-4 lg:col-span-5">
            <PredictionsPanel
              match={match}
              leaderboard={leaderboard}
              token={token}
              user={user}
              onRequireAuth={() => setAuthOpen(true)}
            />
            <ChatPanel
              matchId={DEMO_MATCH_ID}
              messages={chatMessages}
              token={token}
              user={user}
              onRequireAuth={() => setAuthOpen(true)}
            />
          </div>
        </div>

        {/* Mobile single-column tabbed layout */}
        <div className="lg:hidden">
          {tab === 'feed' && <BallFeed balls={balls} summaries={summaries} loading={loading} />}
          {tab === 'predict' && (
            <PredictionsPanel
              match={match}
              leaderboard={leaderboard}
              token={token}
              user={user}
              onRequireAuth={() => setAuthOpen(true)}
            />
          )}
          {tab === 'chat' && (
            <ChatPanel
              matchId={DEMO_MATCH_ID}
              messages={chatMessages}
              token={token}
              user={user}
              onRequireAuth={() => setAuthOpen(true)}
            />
          )}
          {tab === 'ask' && <AskMatchPanel matchId={DEMO_MATCH_ID} />}
        </div>
      </main>

      {/* Mobile bottom tab bar */}
      <nav
        aria-label="Match sections"
        role="tablist"
        className="fixed inset-x-0 bottom-0 z-30 border-t border-slate-800 bg-slate-950/95 px-2 pb-[env(safe-area-inset-bottom)] backdrop-blur-md lg:hidden"
      >
        <div className="grid grid-cols-4">
          {(
            [
              { id: 'feed', label: 'Feed', icon: Radio },
              { id: 'predict', label: 'Predict', icon: Target },
              { id: 'chat', label: 'Chat', icon: MessageSquare },
              { id: 'ask', label: 'Ask AI', icon: Sparkles },
            ] as const
          ).map(({ id, label, icon: Icon }) => {
            const active = tab === id;
            return (
              <button
                key={id}
                role="tab"
                type="button"
                aria-selected={active}
                onClick={() => setTab(id)}
                className={`flex flex-col items-center gap-1 py-2.5 text-[11px] font-semibold transition ${
                  active ? 'text-emerald-400' : 'text-slate-400 hover:text-slate-200'
                }`}
              >
                <Icon className="h-5 w-5" />
                <span>{label}</span>
              </button>
            );
          })}
        </div>
      </nav>

      <AuthModal
        open={authOpen}
        onClose={() => setAuthOpen(false)}
        onAuthenticated={handleAuthenticated}
      />
    </div>
  );
}
