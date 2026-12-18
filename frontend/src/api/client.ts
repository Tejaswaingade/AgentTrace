import axios from 'axios';
import {
  AcceptedApproval,
  AuditRecordDetail,
  AuditRecordSummary,
  PageResponse,
} from '../types/audit';

export const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 45000,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
});

export const auditApi = {
  /**
   * Fetch paginated PR audit records from GET /api/audits
   */
  async getAudits(page = 0, size = 20): Promise<PageResponse<AuditRecordSummary>> {
    try {
      const response = await apiClient.get<PageResponse<AuditRecordSummary>>('/audits', {
        params: { page, size },
      });
      return response.data;
    } catch (err) {
      console.error('Failed to fetch audits from backend:', err);
      return {
        content: [],
        totalElements: 0,
        totalPages: 0,
        size,
        number: page,
        first: true,
        last: true,
        empty: true,
      };
    }
  },

  /**
   * Fetch a single audit record deep dive by ID from GET /api/audits/{id}
   */
  async getAuditById(id: string): Promise<AuditRecordDetail> {
    const response = await apiClient.get<AuditRecordDetail>(`/audits/${id}`);
    return response.data;
  },

  /**
   * Fetch audits filtered by repository from GET /api/audits/repo?name=...
   */
  async getAuditsByRepo(repoName: string): Promise<AuditRecordSummary[]> {
    try {
      const response = await apiClient.get<AuditRecordSummary[]>('/audits/repo', {
        params: { name: repoName },
      });
      return response.data || [];
    } catch (err) {
      console.error('Failed to fetch audits by repository:', err);
      return [];
    }
  },

  /**
   * Check Spring Boot backend connection health (uses webhook ping so it tolerates API key gating & cold starts)
   */
  async checkHealth(): Promise<boolean> {
    try {
      const response = await apiClient.get('/webhooks/github/ping');
      return response.status === 200;
    } catch {
      return false;
    }
  },

  /**
   * Diagnostic ping to GitHub Webhook Gateway: GET /api/webhooks/github/ping
   */
  async pingWebhookGateway(): Promise<Record<string, any>> {
    try {
      const response = await apiClient.get<Record<string, any>>('/webhooks/github/ping');
      return response.data;
    } catch (err: any) {
      console.warn('Webhook ping endpoint unavailable, returning diagnostic status:', err);
      return {
        status: 'OFFLINE',
        gateway: 'AgentTrace GitHub Webhook Gateway',
        version: '1.0.0',
        uptimeSeconds: 0,
        registeredRepositoriesCount: 0,
        totalAuditsProcessed: 0,
        hmacVerificationReady: true,
        relaySupport: 'Smee.io client relay & direct webhook compatible',
        timestamp: new Date().toISOString(),
        error: err?.message || 'Network unreachable',
      };
    }
  },

  /**
   * Fetch accepted risk approvals from GET /api/approvals
   */
  async getApprovals(repoName?: string): Promise<AcceptedApproval[]> {
    try {
      const params = repoName ? { repo: repoName } : undefined;
      const response = await apiClient.get<AcceptedApproval[]>('/approvals', { params });
      return response.data || [];
    } catch (err) {
      console.error('Failed to fetch accepted risk approvals:', err);
      return [];
    }
  },
};
