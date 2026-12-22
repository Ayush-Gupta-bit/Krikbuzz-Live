export type UserRole = 'fan' | 'admin';

export interface User {
  id: string;
  email: string;
  name: string;
  role: UserRole;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface MatchSummary {
  id: string;
  title: string;
  teamA: string;
  teamB: string;
  battingTeam: string;
  status: 'LIVE' | 'INNINGS_BREAK' | 'COMPLETED' | string;
  cycle: number;
  currentInnings: number;
  totalOvers: number;
  targetRuns: number | null;
  lastSeq: number;
  runs: number;
  wickets: number;
  legalBalls: number;
  overs: string;
  runRate: number;
  striker: string | null;
  nonStriker: string | null;
  currentBowler: string | null;
  matchResult: string | null;
}

export interface ScoreboardSnapshot {
  runs: number;
  wickets: number;
  overs: string;
  legalBalls: number;
  runRate: number;
  battingTeam: string;
  innings: number;
  targetRuns: number | null;
  status: string;
}

export interface BallEvent {
  type: 'ball';
  matchId: string;
  seq: number;
  cycle: number;
  innings: number;
  over: number;
  ballInOver: number;
  runs: number;
  runsBatter: number;
  runsExtras: number;
  extraType: 'NONE' | 'WIDE' | 'NO_BALL' | 'BYE' | 'LEG_BYE';
  isLegal: boolean;
  isWicket: boolean;
  wicketType: string | null;
  dismissedPlayer: string | null;
  batter: string;
  bowler: string;
  commentary: string | null;
  scoreboard: ScoreboardSnapshot;
  timestamp: string;
}

export interface CommentaryEvent {
  type: 'commentary';
  matchId: string;
  seq: number;
  commentary: string;
}

export interface PredictionItem {
  id: string;
  matchId: string;
  cycle: number;
  userId: string;
  innings: number;
  over: number;
  bucket: '0-5' | '6-10' | '11+';
  actualRuns: number | null;
  actualBucket: string | null;
  pointsAwarded: number | null;
  status: 'PENDING' | 'SCORED';
  createdAt: string;
  scoredAt: string | null;
}

export interface LeaderboardEntry {
  rank: number;
  userId: string;
  name: string;
  points: number;
  exactHits: number;
  adjacentHits: number;
  scoredCount: number;
  totalPredicted: number;
}

export interface ChatMessage {
  type?: 'chat';
  id: string;
  matchId: string;
  userId: string;
  userName: string;
  text: string;
  createdAt: string;
}

export interface InningsSummary {
  type?: 'innings_summary';
  matchId: string;
  cycle: number;
  innings: number;
  highlights: string[];
  createdAt?: string;
}

export interface AskResponse {
  answer: string;
  grounded: boolean;
}

export type ConnectionState = 'connecting' | 'live' | 'reconnecting' | 'offline';
