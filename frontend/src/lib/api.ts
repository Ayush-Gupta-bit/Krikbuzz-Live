import type {
  AskResponse,
  AuthResponse,
  BallEvent,
  ChatMessage,
  InningsSummary,
  LeaderboardEntry,
  MatchSummary,
  PredictionItem,
  User,
} from '../types';

export class ApiClientError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function request<T>(
  path: string,
  options: RequestInit = {},
  token?: string | null
): Promise<T> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...((options.headers as Record<string, string>) || {}),
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const res = await fetch(path, { ...options, headers });
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;

  if (!res.ok) {
    const msg =
      data?.message ||
      (data?.details ? Object.values(data.details).join(', ') : null) ||
      `Request failed (${res.status})`;
    throw new ApiClientError(res.status, msg);
  }
  return data as T;
}

export const api = {
  signup(email: string, password: string, name: string) {
    return request<AuthResponse>('/api/auth/signup', {
      method: 'POST',
      body: JSON.stringify({ email, password, name }),
    });
  },

  login(email: string, password: string) {
    return request<AuthResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    });
  },

  me(token: string) {
    return request<{ user: User }>('/api/auth/me', { method: 'GET' }, token);
  },

  getMatch(matchId: string) {
    return request<MatchSummary>(`/api/matches/${encodeURIComponent(matchId)}`);
  },

  getBallsSince(matchId: string, since: number) {
    return request<{ balls: BallEvent[] }>(
      `/api/matches/${encodeURIComponent(matchId)}/balls?since=${since}`
    );
  },

  getLeaderboard(matchId: string) {
    return request<{ matchId: string; cycle: number; leaderboard: LeaderboardEntry[] }>(
      `/api/matches/${encodeURIComponent(matchId)}/leaderboard`
    );
  },

  getMyPredictions(matchId: string, token: string) {
    return request<{ predictions: PredictionItem[] }>(
      `/api/matches/${encodeURIComponent(matchId)}/predictions/me`,
      { method: 'GET' },
      token
    );
  },

  submitPrediction(
    matchId: string,
    token: string,
    payload: { innings: number; over: number; bucket: '0-5' | '6-10' | '11+' }
  ) {
    return request<PredictionItem>(
      `/api/matches/${encodeURIComponent(matchId)}/predictions`,
      { method: 'POST', body: JSON.stringify(payload) },
      token
    );
  },

  getChatHistory(matchId: string, limit = 50) {
    return request<{ messages: ChatMessage[] }>(
      `/api/matches/${encodeURIComponent(matchId)}/chat?limit=${limit}`
    );
  },

  postChat(matchId: string, token: string, text: string) {
    return request<ChatMessage>(
      `/api/matches/${encodeURIComponent(matchId)}/chat`,
      { method: 'POST', body: JSON.stringify({ text }) },
      token
    );
  },

  askMatch(matchId: string, question: string) {
    return request<AskResponse>(
      `/api/matches/${encodeURIComponent(matchId)}/ask`,
      { method: 'POST', body: JSON.stringify({ question }) }
    );
  },

  getSummaries(matchId: string) {
    return request<{ summaries: InningsSummary[] }>(
      `/api/matches/${encodeURIComponent(matchId)}/summaries`
    );
  },

  simulateBall(matchId: string, token: string, outcome?: string) {
    return request<{ balls: BallEvent[]; match: MatchSummary }>(
      `/api/matches/${encodeURIComponent(matchId)}/simulate`,
      { method: 'POST', body: JSON.stringify(outcome ? { outcome } : {}) },
      token
    );
  },
};
