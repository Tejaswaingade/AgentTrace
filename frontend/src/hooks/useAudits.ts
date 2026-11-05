import { useState, useEffect, useCallback } from 'react';
import { AuditRecordSummary, PageResponse } from '../types/audit';
import { auditApi } from '../api/client';

export interface UseAuditsReturn {
  audits: AuditRecordSummary[];
  totalElements: number;
  totalPages: number;
  currentPage: number;
  isLoading: boolean;
  error: string | null;
  backendOnline: boolean;
  refetch: () => Promise<void>;
  seedDemoData: () => Promise<void>;
  setPage: (page: number) => void;
  selectedRepo: string;
  setSelectedRepo: (repo: string) => void;
  repositories: string[];
}

export function useAudits(initialPage = 0, pageSize = 20): UseAuditsReturn {
  const [data, setData] = useState<PageResponse<AuditRecordSummary> | null>(null);
  const [currentPage, setCurrentPage] = useState<number>(initialPage);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [backendOnline, setBackendOnline] = useState<boolean>(false);
  const [selectedRepo, setSelectedRepo] = useState<string>('');
  const [allRepos, setAllRepos] = useState<string[]>([
    'Tejaswaingade/AgentTrace',
    'fintech-gateway/payment-processor',
  ]);

  const fetchAudits = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const isOnline = await auditApi.checkHealth();
      setBackendOnline(isOnline);

      if (selectedRepo) {
        const repoAudits = await auditApi.getAuditsByRepo(selectedRepo);
        setData({
          content: repoAudits,
          totalElements: repoAudits.length,
          totalPages: 1,
          size: pageSize,
          number: 0,
          first: true,
          last: true,
          empty: repoAudits.length === 0,
        });
      } else {
        const pageResponse = await auditApi.getAudits(currentPage, pageSize);
        setData(pageResponse);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to fetch audits');
    } finally {
      setIsLoading(false);
    }
  }, [currentPage, pageSize, selectedRepo]);

  const seedDemoData = useCallback(async () => {
    setIsLoading(true);
    try {
      await auditApi.seedAudits();
      await fetchAudits();
    } catch (err) {
      console.error('Failed to seed demo audits:', err);
    } finally {
      setIsLoading(false);
    }
  }, [fetchAudits]);

  useEffect(() => {
    fetchAudits();
  }, [fetchAudits]);

  // Keep a stable, cumulative list of repositories so dropdown never collapses when filtered
  useEffect(() => {
    if (data?.content && data.content.length > 0) {
      setAllRepos((prev) => {
        const set = new Set([...prev, ...data.content.map((a) => a.repositoryName).filter(Boolean)]);
        return Array.from(set);
      });
    }
  }, [data]);

  return {
    audits: data?.content || [],
    totalElements: data?.totalElements || 0,
    totalPages: data?.totalPages || 1,
    currentPage,
    isLoading,
    error,
    backendOnline,
    refetch: fetchAudits,
    seedDemoData,
    setPage: setCurrentPage,
    selectedRepo,
    setSelectedRepo,
    repositories: allRepos,
  };
}
