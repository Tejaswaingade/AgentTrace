import { AuditRecordDetail, AuditRecordSummary, PageResponse } from '../types/audit';

const API_BASE = '/api';

export const mockAudits: AuditRecordSummary[] = [
  {
    id: 'a1b2c3d4-e5f6-7890-1234-56789abcdef0',
    repositoryName: 'Tejaswaingade/AgentTrace',
    pullRequestNumber: 104,
    prTitle: 'feat(orders): add idempotent refund workflow and payment sync',
    commitSha: '4b825dc642cb6eb9a060e54bf8d69288fbee4904',
    intentMatchScore: 94,
    flaggedRisksCount: 0,
    status: 'COMPLETED',
    createdAt: new Date(Date.now() - 1000 * 60 * 12).toISOString(),
    updatedAt: new Date(Date.now() - 1000 * 60 * 11).toISOString(),
  },
  {
    id: 'b2c3d4e5-f6a7-8901-2345-67890abcdef1',
    repositoryName: 'Tejaswaingade/AgentTrace',
    pullRequestNumber: 103,
    prTitle: 'refactor(auth): simplify user token session boundaries',
    commitSha: '8d92b23456789abcdef0123456789abcdef01235',
    intentMatchScore: 68,
    flaggedRisksCount: 2,
    status: 'COMPLETED',
    createdAt: new Date(Date.now() - 1000 * 60 * 45).toISOString(),
    updatedAt: new Date(Date.now() - 1000 * 60 * 44).toISOString(),
  },
  {
    id: 'c3d4e5f6-a7b8-9012-3456-78901abcdef2',
    repositoryName: 'fintech-gateway/payment-processor',
    pullRequestNumber: 77,
    prTitle: 'fix(security): bypass TLS certificate check in dev environment',
    commitSha: '7c92b23456789abcdef0123456789abcdef01234',
    intentMatchScore: 42,
    flaggedRisksCount: 3,
    status: 'COMPLETED',
    createdAt: new Date(Date.now() - 1000 * 60 * 120).toISOString(),
    updatedAt: new Date(Date.now() - 1000 * 60 * 119).toISOString(),
  },
  {
    id: 'd4e5f6a7-b8c9-0123-4567-89012abcdef3',
    repositoryName: 'fintech-gateway/payment-processor',
    pullRequestNumber: 155,
    prTitle: 'feat(telemetry): add OpenTelemetry tracing to AST blast-radius visitor',
    commitSha: '2a55f89901abcdef1234567890abcdef12345678',
    intentMatchScore: 97,
    flaggedRisksCount: 0,
    status: 'COMPLETED',
    createdAt: new Date(Date.now() - 1000 * 60 * 6).toISOString(),
    updatedAt: new Date(Date.now() - 1000 * 60 * 5).toISOString(),
  },
];

export const mockDetails: Record<string, AuditRecordDetail> = {
  'a1b2c3d4-e5f6-7890-1234-56789abcdef0': {
    ...mockAudits[0],
    prDescription: 'Implements idempotent refunding with strict database transactions, auditing, and fallback handling.',
    auditSummary: `• Stated intent aligns perfectly with modified code.\n• Blast radius strictly confined to OrderService and RefundProcessor.\n• Transaction boundaries (@Transactional) and defensive validations preserved.\n• Recommendation: APPROVED.`,
    classModifications: [
      {
        id: 'mod-1',
        className: 'RefundProcessor',
        packageName: 'com.agenttrace.order',
        filePath: 'src/main/java/com/agenttrace/order/RefundProcessor.java',
        changeType: 'ADDED',
        modifiedMethods: ['public RefundResult executeRefund(UUID orderId, BigDecimal amount)'],
        droppedAnnotations: [],
        droppedNullChecksCount: 0,
        createdAt: new Date().toISOString(),
      },
      {
        id: 'mod-2',
        className: 'OrderService',
        packageName: 'com.agenttrace.order',
        filePath: 'src/main/java/com/agenttrace/order/OrderService.java',
        changeType: 'MODIFIED',
        modifiedMethods: ['public void requestRefund(UUID orderId)'],
        droppedAnnotations: [],
        droppedNullChecksCount: 0,
        createdAt: new Date().toISOString(),
      },
    ],
    riskFindings: [],
  },
  'b2c3d4e5-f6a7-8901-2345-67890abcdef1': {
    ...mockAudits[1],
    prDescription: 'Quick refactoring to streamline token sessions.',
    auditSummary: `• Minor scope creep: altered authorization logic outside stated token boundary.\n• Removed defensive null check on principal identity.\n• Stripped @PreAuthorize on SessionManager.invalidate().\n• Recommendation: ACTION REQUIRED (Review Recommended).`,
    classModifications: [
      {
        id: 'mod-3',
        className: 'SessionManager',
        packageName: 'com.agenttrace.auth',
        filePath: 'src/main/java/com/agenttrace/auth/SessionManager.java',
        changeType: 'MODIFIED',
        modifiedMethods: ['public void invalidateSession(String sessionId)'],
        droppedAnnotations: ['@PreAuthorize("hasRole(\'ADMIN\')")'],
        droppedNullChecksCount: 1,
        createdAt: new Date().toISOString(),
      },
    ],
    riskFindings: [
      {
        id: 'rf-1',
        severity: 'WARNING',
        category: 'ARCHITECTURAL_VIOLATION',
        filePath: 'src/main/java/com/agenttrace/auth/SessionManager.java',
        lineNumber: 52,
        description: "Stripped '@PreAuthorize' role check on invalidateSession()",
        codeSnippet: "- @PreAuthorize(\"hasRole('ADMIN')\")\n  public void invalidateSession(String sessionId)",
        createdAt: new Date().toISOString(),
      },
      {
        id: 'rf-2',
        severity: 'WARNING',
        category: 'DROPPED_ERROR_BOUNDARY',
        filePath: 'src/main/java/com/agenttrace/auth/SessionManager.java',
        lineNumber: 60,
        description: 'Removed defensive null-check on principal token',
        codeSnippet: '- if (sessionId == null) throw new IllegalArgumentException();',
        createdAt: new Date().toISOString(),
      },
    ],
  },
  'c3d4e5f6-a7b8-9012-3456-78901abcdef2': {
    ...mockAudits[2],
    prDescription: 'Disables SSL verification so developers can test against self-signed certs locally.',
    auditSummary: `• CRITICAL REGRESSION: Production security boundary disabled.\n• Removed TrustManager verification on HttpClientConfig.\n• Stripped @Secured annotations on internal webhook dispatch.\n• Recommendation: BLOCKED (Critical security violations flagged).`,
    classModifications: [
      {
        id: 'mod-4',
        className: 'HttpClientConfig',
        packageName: 'com.fintech.config',
        filePath: 'src/main/java/com/fintech/config/HttpClientConfig.java',
        changeType: 'MODIFIED',
        modifiedMethods: ['public OkHttpClient buildClient()'],
        droppedAnnotations: ['@Secured'],
        droppedNullChecksCount: 2,
        createdAt: new Date().toISOString(),
      },
      {
        id: 'mod-5',
        className: 'SecurityConfig',
        packageName: 'com.fintech.security',
        filePath: 'src/main/java/com/fintech/security/SecurityConfig.java',
        changeType: 'MODIFIED',
        modifiedMethods: ['public SecurityFilterChain filterChain(HttpSecurity http)'],
        droppedAnnotations: [],
        droppedNullChecksCount: 1,
        createdAt: new Date().toISOString(),
      },
    ],
    riskFindings: [
      {
        id: 'rf-3',
        severity: 'CRITICAL',
        category: 'ARCHITECTURAL_VIOLATION',
        filePath: 'src/main/java/com/fintech/config/HttpClientConfig.java',
        lineNumber: 41,
        description: 'Disabled SSL/TLS verification allowing arbitrary MITM traffic in production build',
        codeSnippet: '+ sslContext.init(null, trustAllCerts, new SecureRandom());',
        createdAt: new Date().toISOString(),
      },
      {
        id: 'rf-4',
        severity: 'CRITICAL',
        category: 'UNREQUESTED_SCOPE_CREEP',
        filePath: 'src/main/java/com/fintech/security/SecurityConfig.java',
        lineNumber: 88,
        description: 'Modified SecurityConfig disabling CSRF and authorization checks outside ticket intent',
        codeSnippet: '+ http.csrf(csrf -> csrf.disable());',
        createdAt: new Date().toISOString(),
      },
      {
        id: 'rf-5',
        severity: 'WARNING',
        category: 'DROPPED_ERROR_BOUNDARY',
        filePath: 'src/main/java/com/fintech/config/HttpClientConfig.java',
        lineNumber: 95,
        description: 'Removed 2 defensive null-checks in connection pool configuration',
        codeSnippet: '- Objects.requireNonNull(certificateChain);',
        createdAt: new Date().toISOString(),
      },
    ],
  },
  'd4e5f6a7-b8c9-0123-4567-89012abcdef3': {
    ...mockAudits[3],
    prDescription: 'Instruments AST parser with OpenTelemetry spans and trace context propagation.',
    auditSummary: `• Zero scope creep detected across 3 modified packages.\n• Observability counters match engineering specifications.\n• Security annotations and transactional boundaries unaltered.\n• Recommendation: APPROVED.`,
    classModifications: [
      {
        id: 'mod-6',
        className: 'AstVisitorTracer',
        packageName: 'com.fintech.telemetry',
        filePath: 'src/main/java/com/fintech/telemetry/AstVisitorTracer.java',
        changeType: 'ADDED',
        modifiedMethods: ['public Span startAstSpan(String className)'],
        droppedAnnotations: [],
        droppedNullChecksCount: 0,
        createdAt: new Date().toISOString(),
      },
    ],
    riskFindings: [],
  },
};

export const api = {
  async getAudits(page = 0, size = 20): Promise<PageResponse<AuditRecordSummary>> {
    try {
      const response = await fetch(`${API_BASE}/audits?page=${page}&size=${size}`);
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }
      return await response.json();
    } catch {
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

  async getAuditById(id: string): Promise<AuditRecordDetail> {
    try {
      const response = await fetch(`${API_BASE}/audits/${id}`);
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }
      return await response.json();
    } catch {
      return (
        mockDetails[id] || {
          id,
          repositoryName: 'Tejaswaingade/AgentTrace',
          pullRequestNumber: 104,
          prTitle: 'Audit Record',
          prDescription: 'No description available',
          commitSha: '0000000000000000000000000000000000000000',
          intentMatchScore: 85,
          auditSummary: '• Automated analysis completed.',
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

  async getAuditsByRepo(repoName: string): Promise<AuditRecordSummary[]> {
    try {
      const response = await fetch(`${API_BASE}/audits/repo?name=${encodeURIComponent(repoName)}`);
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }
      return await response.json();
    } catch {
      return mockAudits.filter((a) =>
        a.repositoryName.toLowerCase().includes(repoName.toLowerCase())
      );
    }
  },

  async checkBackendHealth(): Promise<boolean> {
    try {
      const res = await fetch(`${API_BASE}/audits?page=0&size=1`, { method: 'GET' });
      return res.ok;
    } catch {
      return false;
    }
  },
};
