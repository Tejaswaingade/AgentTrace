import { useState, useEffect, useCallback } from 'react';
import { AuditRecordDetail } from '../types/audit';
import { auditApi } from '../api/client';

export interface UseAuditDetailReturn {
  audit: AuditRecordDetail | null;
  isLoading: boolean;
  error: string | null;
  refetch: () => Promise<void>;
}

export function useAuditDetail(auditId: string | null): UseAuditDetailReturn {
  const [audit, setAudit] = useState<AuditRecordDetail | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const fetchDetail = useCallback(async () => {
    if (!auditId) {
      setAudit(null);
      return;
    }

    setIsLoading(true);
    setError(null);
    try {
      const data = await auditApi.getAuditById(auditId);
      setAudit(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to fetch audit detail');
    } finally {
      setIsLoading(false);
    }
  }, [auditId]);

  useEffect(() => {
    fetchDetail();
  }, [fetchDetail]);

  return {
    audit,
    isLoading,
    error,
    refetch: fetchDetail,
  };
}

