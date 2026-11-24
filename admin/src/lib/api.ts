// ─── Type Definitions ────────────────────────────────────────────────────────

export type Verdict = 'VERIFIED' | 'SCAM' | 'PENDING' | 'UNKNOWN';
export type EmploymentType = 'FULL_TIME' | 'INTERNSHIP' | 'CONTRACT' | 'PART_TIME';

export interface RuleSignal {
  rule_id: string;
  name: string;
  description: string;
  impact: 'HIGH' | 'MEDIUM' | 'LOW';
  score_delta: number;
  passed: boolean;
}

export interface ExtractedDetails {
  company: string | null;
  role: string | null;
  deadline: string | null;
  apply_link: string | null;
  stipend: string | null;
  cgpa_cutoff: number | null;
  branches: string[];
  batch_years: number[];
  employment_type: EmploymentType | null;
  location: string | null;
  package_lpa: number | null;
}

export interface Post {
  id: string;
  raw_text: string;
  extracted: ExtractedDetails;
  verdict: Verdict;
  trust_score: number;
  signals: RuleSignal[];
  ai_fallback_used: boolean;
  upvote_count: number;
  downvote_count: number;
  submitted_by: string;
  submitted_at: string;
  updated_at: string;
  source_channel: string | null;
  moderator_note: string | null;
}

export interface AuditLog {
  id: string;
  moderator_email: string;
  post_id: string;
  post_company: string | null;
  post_role: string | null;
  action: 'VERIFY' | 'SCAM' | 'EDIT' | 'ADD_COMPANY';
  note: string | null;
  timestamp: string;
}

export interface KnownCompany {
  id: string;
  name: string;
  official_domains: string[];
  aliases: string[];
  created_at: string;
}

export interface UserProfile {
  id: string;
  email: string;
  display_name: string;
  is_moderator: boolean;
  photo_url: string | null;
}

export interface PaginatedResponse<T> {
  count: number;
  next: string | null;
  previous: string | null;
  results: T[];
}

export interface DashboardStats {
  total_posts: number;
  pending_queue: number;
  verified_today: number;
  scams_flagged: number;
  recent_activity: AuditLog[];
}

// ─── API Client ───────────────────────────────────────────────────────────────

const API_BASE = process.env.NEXT_PUBLIC_API_BASE_URL ?? 'http://localhost:8000/api/v1';

type FetchOptions = RequestInit & { token?: string | null };

async function apiFetch<T>(
  path: string,
  { token, ...options }: FetchOptions = {}
): Promise<T> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(options.headers as Record<string, string>),
  };

  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  const res = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
  });

  if (!res.ok) {
    let message = `API error ${res.status}`;
    try {
      const body = await res.json();
      message = body.detail ?? body.message ?? message;
    } catch {
      // ignore
    }
    throw new Error(message);
  }

  if (res.status === 204) return undefined as T;
  return res.json() as Promise<T>;
}

// ─── Auth ─────────────────────────────────────────────────────────────────────

export async function fetchMe(token: string): Promise<UserProfile> {
  return apiFetch<UserProfile>('/me', { token });
}

// ─── Moderation Queue ─────────────────────────────────────────────────────────

export async function fetchQueue(
  token: string,
  page = 1
): Promise<PaginatedResponse<Post>> {
  return apiFetch<PaginatedResponse<Post>>(`/mod/queue?page=${page}`, { token });
}

export async function verifyPost(token: string, id: string, note?: string): Promise<Post> {
  return apiFetch<Post>(`/mod/posts/${id}/verify`, {
    method: 'POST',
    token,
    body: JSON.stringify({ note: note ?? '' }),
  });
}

export async function markScam(token: string, id: string, note?: string): Promise<Post> {
  return apiFetch<Post>(`/mod/posts/${id}/scam`, {
    method: 'POST',
    token,
    body: JSON.stringify({ note: note ?? '' }),
  });
}

export async function patchPost(
  token: string,
  id: string,
  fields: Partial<ExtractedDetails>
): Promise<Post> {
  return apiFetch<Post>(`/mod/posts/${id}`, {
    method: 'PATCH',
    token,
    body: JSON.stringify({ extracted: fields }),
  });
}

// ─── Companies ───────────────────────────────────────────────────────────────

export interface AddCompanyPayload {
  name: string;
  official_domains: string[];
  aliases: string[];
}

export async function fetchCompanies(
  token: string,
  page = 1
): Promise<PaginatedResponse<KnownCompany>> {
  return apiFetch<PaginatedResponse<KnownCompany>>(`/mod/companies?page=${page}`, { token });
}

export async function addCompany(
  token: string,
  payload: AddCompanyPayload
): Promise<KnownCompany> {
  return apiFetch<KnownCompany>('/mod/companies', {
    method: 'POST',
    token,
    body: JSON.stringify(payload),
  });
}

// ─── Audit Log ───────────────────────────────────────────────────────────────

export async function fetchAuditLog(
  token: string,
  params: { page?: number; search?: string; action?: string } = {}
): Promise<PaginatedResponse<AuditLog>> {
  const qs = new URLSearchParams();
  if (params.page) qs.set('page', String(params.page));
  if (params.search) qs.set('search', params.search);
  if (params.action) qs.set('action', params.action);
  return apiFetch<PaginatedResponse<AuditLog>>(`/mod/audit-logs?${qs.toString()}`, { token });
}

// ─── Posts Feed ───────────────────────────────────────────────────────────────

export interface FetchPostsParams {
  page?: number;
  verdict?: Verdict | '';
  search?: string;
}

export async function fetchPosts(
  token: string,
  params: FetchPostsParams = {}
): Promise<PaginatedResponse<Post>> {
  const qs = new URLSearchParams();
  if (params.page) qs.set('page', String(params.page));
  if (params.verdict) qs.set('verdict', params.verdict);
  if (params.search) qs.set('search', params.search);
  return apiFetch<PaginatedResponse<Post>>(`/posts?${qs.toString()}`, { token });
}

export async function fetchPostDetail(token: string, id: string): Promise<Post> {
  return apiFetch<Post>(`/posts/${id}`, { token });
}

// ─── Dashboard Stats ──────────────────────────────────────────────────────────

export async function fetchDashboardStats(token: string): Promise<DashboardStats> {
  return apiFetch<DashboardStats>('/mod/stats', { token });
}
