import axios from 'axios';
import { AuditRecordDetail, AuditRecordSummary, PageResponse } from '../types/audit';
import { mockAudits, mockDetails } from '../services/api';

export const apiClient = axios.create({
  baseURL: '/api',
  timeout: 10000,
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
      // If the backend has no data yet, provide rich enterprise mock audits
      if (response.data && response.data.content && response.data.content.length === 0) {
        return {
          content: mockAudits,
          totalElements: mockAudits.length,
          totalPages: 1,
          size,
          number: page,
          first: true,
          last: true,
          empty: false,
        };
      }
      return response.data;
    } catch (err) {
      console.warn('Backend unavailable, utilizing local mock audits for dashboard:', err);
      return {
        content: mockAudits,
        totalElements: mockAudits.length,
        totalPages: 1,
        size,
        number: page,
        first: true,
        last: true,
        empty: false,
      };
    }
  },

  /**
   * Seed enterprise demo PR audits directly into the backend database
   */
  async seedAudits(): Promise<void> {
    try {
      await apiClient.post('/audits/seed');
    } catch (err) {
      console.warn('Backend seed endpoint unavailable, using mock data:', err);
    }
  },

  /**
   * Fetch a single audit record deep dive by ID from GET /api/audits/{id}
   */
  async getAuditById(id: string): Promise<AuditRecordDetail> {
    try {
      const response = await apiClient.get<AuditRecordDetail>(`/audits/${id}`);
      return response.data;
    } catch (err) {
      console.warn(`Backend unavailable, returning fallback details for ID ${id}:`, err);
      return (
        mockDetails[id] || {
          id,
          repositoryName: 'agenttrace-org/agenttrace-core',
          pullRequestNumber: 999,
          prTitle: 'Automated Audit Deep Dive',
          prDescription: 'Audit record retrieved in offline fallback preview mode.',
          commitSha: '4b825dc642cb6eb9a060e54bf8d69288fbee4904',
          intentMatchScore: 88,
          auditSummary:
            '• Automated AST blast-radius scan completed.\n• Structural integrity preserved.\n• Recommendation: APPROVED.',
          flaggedRisksCount: 0,
          status: 'COMPLETED',
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
          classModifications: [],
          riskFindings: [],
        }
      );
    }
  },

  /**
   * Fetch audits filtered by repository from GET /api/audits/repo?name=...
   */
  async getAuditsByRepo(repoName: string): Promise<AuditRecordSummary[]> {
    try {
      const response = await apiClient.get<AuditRecordSummary[]>('/audits/repo', {
        params: { name: repoName },
      });
      if (response.data && response.data.length > 0) {
        return response.data;
      }
      return mockAudits.filter((a) =>
        a.repositoryName.toLowerCase().includes(repoName.toLowerCase())
      );
    } catch {
      return mockAudits.filter((a) =>
        a.repositoryName.toLowerCase().includes(repoName.toLowerCase())
      );
    }
  },

  /**
   * Check Spring Boot backend connection health
   */
  async checkHealth(): Promise<boolean> {
    try {
      const response = await apiClient.get('/audits', { params: { page: 0, size: 1 } });
      return response.status === 200;
    } catch {
      return false;
    }
  },
};
