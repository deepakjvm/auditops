import { useCallback, useEffect, useRef, useState } from "react";
import type { FilterHandlers, GridApi } from "ag-grid-community";

const passThroughHandler = () => ({
  doesFilterPass: () => true,
});

/**
 * Pass-through AG Grid v36 filter handlers for server-filtered grids.
 * Keeps AG Grid's column filter UI, active filter icons, and filter model state
 * while letting the backend decide matching rows across the entire dataset.
 */
export const SERVER_FILTER_HANDLERS: FilterHandlers = {
  agTextColumnFilter: passThroughHandler,
  agNumberColumnFilter: passThroughHandler,
  agDateColumnFilter: passThroughHandler,
};

export function sanitizeGridFilterModel(
  model: Record<string, any> | null | undefined,
  excludeColIds?: Set<string> | string[]
): Record<string, any> | undefined {
  if (!model || typeof model !== "object") {
    return undefined;
  }
  const excluded =
    excludeColIds instanceof Set
      ? excludeColIds
      : Array.isArray(excludeColIds)
        ? new Set(excludeColIds)
        : null;

  const cleaned: Record<string, any> = {};
  for (const [colId, colModel] of Object.entries(model)) {
    if (excluded?.has(colId)) continue;
    if (colModel && typeof colModel === "object" && Object.keys(colModel).length > 0) {
      cleaned[colId] = colModel;
    }
  }
  return Object.keys(cleaned).length > 0 ? cleaned : undefined;
}

export interface UseServerGridFiltersOptions {
  debounceMs?: number;
  excludeColIds?: string[];
}

export interface GridSort {
  field: string;
  order: "ASC" | "DESC";
}

/**
 * No-op client comparator for server-sorted AG Grid tables.
 * Keeps AG Grid header sort indicators and onSortChanged active while
 * preserving the row order returned by the backend.
 */
export const SERVER_SORT_COMPARATOR = () => 0;

export function extractGridSort(
  api: GridApi<any> | null | undefined,
  fallback: GridSort
): GridSort {
  if (!api) return fallback;
  const colState = api.getColumnState?.() || [];
  const sortedCols = colState
    .filter((c) => c.sort === "asc" || c.sort === "desc")
    .sort((a, b) => (a.sortIndex ?? 0) - (b.sortIndex ?? 0));
  if (sortedCols.length === 0) {
    return fallback;
  }
  const primary = sortedCols[0];
  return {
    field: primary.colId,
    order: primary.sort === "desc" ? "DESC" : "ASC",
  };
}

export function useServerGridSort(defaultSort: GridSort) {
  const [sort, setSort] = useState<GridSort>(defaultSort);
  const lastJsonRef = useRef<string>(JSON.stringify(defaultSort));

  const syncGridSort = useCallback(
    (api: GridApi<any> | null | undefined) => {
      const next = extractGridSort(api, defaultSort);
      const nextJson = JSON.stringify(next);
      if (nextJson === lastJsonRef.current) {
        return;
      }
      lastJsonRef.current = nextJson;
      setSort(next);
    },
    [defaultSort.field, defaultSort.order]
  );

  const resetGridSort = useCallback(() => {
    const nextJson = JSON.stringify(defaultSort);
    if (nextJson === lastJsonRef.current) {
      return;
    }
    lastJsonRef.current = nextJson;
    setSort(defaultSort);
  }, [defaultSort.field, defaultSort.order]);

  return {
    sort,
    syncGridSort,
    resetGridSort,
  };
}

export function useServerGridFilters({
  debounceMs = 200,
  excludeColIds,
}: UseServerGridFiltersOptions = {}) {
  const [gridFilters, setGridFilters] = useState<Record<string, any> | undefined>(undefined);
  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const lastJsonRef = useRef<string>("");
  const excludeKey = excludeColIds?.join(",") ?? "";

  useEffect(() => {
    return () => {
      if (timerRef.current) {
        clearTimeout(timerRef.current);
      }
    };
  }, []);

  const commitFilters = useCallback((next: Record<string, any> | undefined) => {
    const nextJson = next ? JSON.stringify(next) : "";
    if (nextJson === lastJsonRef.current) {
      return;
    }
    lastJsonRef.current = nextJson;
    setGridFilters(next);
  }, []);

  const syncGridFilters = useCallback(
    (api: GridApi<any> | null | undefined, immediate = false) => {
      if (timerRef.current) {
        clearTimeout(timerRef.current);
        timerRef.current = null;
      }
      if (!api) return;

      const excluded = excludeKey ? excludeKey.split(",") : undefined;
      const next = sanitizeGridFilterModel(api.getFilterModel(), excluded);

      if (immediate || debounceMs <= 0) {
        commitFilters(next);
        return;
      }

      timerRef.current = setTimeout(() => {
        timerRef.current = null;
        commitFilters(next);
      }, debounceMs);
    },
    [commitFilters, debounceMs, excludeKey]
  );

  const resetGridFilters = useCallback(() => {
    if (timerRef.current) {
      clearTimeout(timerRef.current);
      timerRef.current = null;
    }
    commitFilters(undefined);
  }, [commitFilters]);

  return {
    gridFilters,
    syncGridFilters,
    resetGridFilters,
  };
}
