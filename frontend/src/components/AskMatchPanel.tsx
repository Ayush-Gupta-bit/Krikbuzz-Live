import { useRef, useState } from 'react';
import { Mic, MicOff, Send, ShieldCheck, ShieldQuestion, Volume2, VolumeX } from 'lucide-react';
import { api, ApiClientError } from '../lib/api';

interface QaEntry {
  id: string;
  question: string;
  answer: string;
  grounded: boolean;
}

const SUGGESTIONS = [
  'Who is the top scorer?',
  'Who has taken the most wickets?',
  'How many extras were bowled?',
  'How many sixes and fours?',
  'What happened on the last ball?',
  'Weather at the stadium?',
];

interface SpeechRecognitionInstance {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((e: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

function getSpeechRecognition(): (new () => SpeechRecognitionInstance) | null {
  const w = window as unknown as {
    SpeechRecognition?: new () => SpeechRecognitionInstance;
    webkitSpeechRecognition?: new () => SpeechRecognitionInstance;
  };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null;
}

export function AskMatchPanel({ matchId }: { matchId: string }) {
  const [question, setQuestion] = useState('');
  const [entries, setEntries] = useState<QaEntry[]>([]);
  const [asking, setAsking] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [listening, setListening] = useState(false);
  const [speakAnswers, setSpeakAnswers] = useState(false);
  const recRef = useRef<SpeechRecognitionInstance | null>(null);

  const ask = async (rawQ: string) => {
    const q = rawQ.trim();
    if (!q) return;
    setAsking(true);
    setError(null);
    try {
      const res = await api.askMatch(matchId, q);
      setEntries((prev) => [
        { id: `${Date.now()}`, question: q, answer: res.answer, grounded: res.grounded },
        ...prev,
      ]);
      setQuestion('');
      if (speakAnswers && 'speechSynthesis' in window) {
        window.speechSynthesis.cancel();
        window.speechSynthesis.speak(new SpeechSynthesisUtterance(res.answer));
      }
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to ask match right now');
    } finally {
      setAsking(false);
    }
  };

  const toggleVoice = () => {
    if (listening) {
      recRef.current?.stop();
      setListening(false);
      return;
    }
    const Ctor = getSpeechRecognition();
    if (!Ctor) {
      setError('Voice input is not supported in this browser (try Chrome or Edge).');
      return;
    }
    setError(null);
    const rec = new Ctor();
    rec.lang = 'en-IN';
    rec.interimResults = false;
    rec.maxAlternatives = 1;
    rec.onresult = (event) => {
      const transcript = event.results[0]?.[0]?.transcript ?? '';
      if (transcript) {
        setQuestion(transcript);
        void ask(transcript);
      }
    };
    rec.onerror = () => {
      setListening(false);
      setError('Could not capture voice input. Please try again.');
    };
    rec.onend = () => setListening(false);
    recRef.current = rec;
    setListening(true);
    rec.start();
  };

  return (
    <section className="space-y-4 rounded-2xl border border-slate-800 bg-slate-900/90 p-4">
      <div className="flex items-center justify-between gap-2">
        <div>
          <h2 className="text-sm font-semibold text-white">Ask the Match</h2>
          <p className="text-xs text-slate-400">
            Strictly grounded in stored ball-by-ball stats. Refuses what data can&apos;t prove.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setSpeakAnswers((v) => !v)}
          aria-pressed={speakAnswers}
          aria-label={speakAnswers ? 'Mute spoken answers' : 'Read answers aloud'}
          className={`rounded-xl border p-2 transition ${
            speakAnswers
              ? 'border-emerald-500/50 bg-emerald-500/15 text-emerald-300'
              : 'border-slate-700 bg-slate-950 text-slate-400 hover:text-white'
          }`}
        >
          {speakAnswers ? <Volume2 className="h-4 w-4" /> : <VolumeX className="h-4 w-4" />}
        </button>
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault();
          void ask(question);
        }}
        className="flex items-center gap-2"
      >
        <label htmlFor="ask-input" className="sr-only">
          Ask a question about the match
        </label>
        <input
          id="ask-input"
          type="text"
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          placeholder="Ask about top scorer, wickets, extras…"
          className="flex-1 rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-500/30"
        />
        <button
          type="button"
          onClick={toggleVoice}
          aria-label={listening ? 'Stop voice input' : 'Ask with voice'}
          className={`inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border transition focus:outline-none focus:ring-2 focus:ring-emerald-400 ${
            listening
              ? 'animate-pulse border-red-500 bg-red-500 text-white'
              : 'border-slate-700 bg-slate-950 text-emerald-300 hover:border-emerald-500'
          }`}
        >
          {listening ? <MicOff className="h-4 w-4" /> : <Mic className="h-4 w-4" />}
        </button>
        <button
          type="submit"
          disabled={asking || !question.trim()}
          aria-label="Submit question"
          className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-emerald-500 text-slate-950 transition hover:bg-emerald-400 focus:outline-none focus:ring-2 focus:ring-emerald-400 disabled:opacity-50"
        >
          <Send className="h-4 w-4" />
        </button>
      </form>

      <div className="flex flex-wrap gap-1.5">
        {SUGGESTIONS.map((s) => (
          <button
            key={s}
            type="button"
            disabled={asking}
            onClick={() => void ask(s)}
            className="rounded-full border border-slate-700 bg-slate-950 px-3 py-1 text-xs text-slate-300 transition hover:border-emerald-500 hover:text-emerald-300 disabled:opacity-50"
          >
            {s}
          </button>
        ))}
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-xl border border-red-500/40 bg-red-500/10 px-3 py-2 text-xs text-red-200"
        >
          {error}
        </div>
      )}

      {entries.length > 0 && (
        <ul className="space-y-2.5">
          {entries.map((item) => (
            <li key={item.id} className="rounded-xl border border-slate-800 bg-slate-950 p-3.5">
              <p className="text-xs font-semibold text-slate-400">Q: {item.question}</p>
              <p className="mt-1.5 text-sm leading-relaxed text-white">{item.answer}</p>
              <div className="mt-2">
                {item.grounded ? (
                  <span className="inline-flex items-center gap-1 rounded-full bg-emerald-500/15 px-2 py-0.5 text-[11px] font-semibold text-emerald-300">
                    <ShieldCheck className="h-3 w-3" /> Grounded in match data
                  </span>
                ) : (
                  <span className="inline-flex items-center gap-1 rounded-full bg-amber-500/15 px-2 py-0.5 text-[11px] font-semibold text-amber-300">
                    <ShieldQuestion className="h-3 w-3" /> Refused · Not in stored data
                  </span>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
