export type AuditStatus = 'PENDING' | 'ANALYZING' | 'COMPLETED' | 'FAILED';

export type RiskSeverity = 'CRITICAL' | 'WARNING' | 'INFO';

export type RiskCategory =
  | 'UNREQUESTED_SCOPE_CREEP'
  | 'DROPPED_ERROR_BOUNDARY'
  | 'PHANTOM_API'
  | 'ARCHITECTURAL_VIOLATION';

export type ChangeType = 'ADDED' | 'MODIFIED' | 'DELETED';

export interface AuditRecordSummary {
  id: string;
  repositoryName: string;
  pullRequestNumber: number;
  prTitle: string;
  commitSha: string;
  intentMatchScore: number | null;
  flaggedRisksCount: number;
  status: AuditStatus;
  createdAt: string;
  updatedAt: string;
}

export interface ClassModification {
  id: string;
  className: string;
  packageName: string;
  filePath: string;
  changeType: ChangeType;
  modifiedMethods: string[];
  droppedAnnotations: string[];
  droppedNullChecksCount: number;
  createdAt: string;
}

export interface RiskFinding {
  id: string;
  severity: RiskSeverity;
  category: RiskCategory;
  filePath: string;
  lineNumber: number | null;
  description: string;
  codeSnippet: string | null;
  createdAt: string;
}

export interface AuditRecordDetail {
  id: string;
  repositoryName: string;
  pullRequestNumber: number;
  prTitle: string;
  prDescription: string | null;
  commitSha: string;
  intentMatchScore: number | null;
  auditSummary: string | null;
  flaggedRisksCount: number;
  status: AuditStatus;
  createdAt: string;
  updatedAt: string;
  classModifications: ClassModification[];
  riskFindings: RiskFinding[];
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
  first: boolean;
  last: boolean;
  empty: boolean;
}

