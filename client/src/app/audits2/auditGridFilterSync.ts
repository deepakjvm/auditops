import { addDays, format, parseISO, subDays } from "date-fns";

export type GridDateRange = {
  from?: string;
  to?: string;
};

interface TextConditionLike {
  filterType?: string;
  type?: string | null;
  filter?: string | null;
}

interface TextModelLike extends TextConditionLike {
  operator?: string;
  conditions?: TextConditionLike[];
}

interface DateModelLike {
  filterType?: string;
  type?: string | null;
  dateFrom?: string | null;
  dateTo?: string | null;
}

const STATUS_ENTRIES: Array<{ key: string; gridLabel: string; aliases?: string[] }> = [
  { key: "unscheduled", gridLabel: "Unscheduled" },
  { key: "unassigned", gridLabel: "Unassigned", aliases: ["scheduled"] },
  { key: "running", gridLabel: "Running" },
  { key: "missed", gridLabel: "Missed" },
  { key: "assigned", gridLabel: "Pending" },
  {
    key: "in-review",
    gridLabel: "In Review",
    aliases: ["in-review", "in_review", "inreview"],
  },
  { key: "completed", gridLabel: "Completed" },
  { key: "cancelled", gridLabel: "Cancelled" },
];

export const normalizeGridDateStr = (val?: string | null): string | undefined => {
  if (!val) return undefined;
  const trimmed = String(val).trim();
  if (!trimmed) return undefined;
  return trimmed.split(" ")[0].split("T")[0];
};

export const normalizeStatusKeyForGrid = (raw?: string | null): string => {
  const s = (raw || "").toLowerCase().trim();
  if (!s || s === "all") return "";
  if (s === "scheduled") return "unassigned";
  if (s === "inreview" || s === "in_review") return "in-review";
  return s;
};

export const getDesiredStatusGridFilter = (statusKey: string): TextModelLike | null => {
  const normalized = normalizeStatusKeyForGrid(statusKey);
  if (!normalized) return null;
  if (normalized === "pending") {
    return {
      filterType: "text",
      operator: "AND",
      conditions: [
        { filterType: "text", type: "notEqual", filter: "Completed" },
        { filterType: "text", type: "notEqual", filter: "Cancelled" },
      ],
    };
  }
  const entry = STATUS_ENTRIES.find((item) => item.key === normalized);
  if (!entry) return null;
  return {
    filterType: "text",
    type: "equals",
    filter: entry.gridLabel,
  };
};

/**
 * Resolves an AG Grid `status` column filter model back to a top-bar status key.
 * Returns `null` when the column filter is cleared, a status key when cleanly matched,
 * or `undefined` when the user entered an ambiguous/complex filter that should stay grid-only.
 */
export const resolveStatusFromGridModel = (model: any): string | null | undefined => {
  if (!model) return null;
  const m = model as TextModelLike;

  if (Array.isArray(m.conditions)) {
    if (m.operator === "AND" && m.conditions.length === 2) {
      const notEquals = m.conditions
        .filter((c) => c?.type === "notEqual" && c?.filter)
        .map((c) => String(c.filter).trim().toLowerCase())
        .sort();
      if (notEquals.length === 2 && notEquals[0] === "cancelled" && notEquals[1] === "completed") {
        return "pending";
      }
    }
    return undefined;
  }

  const filterType = m.type || "contains";
  if (
    filterType === "notEqual" ||
    filterType === "notContains" ||
    filterType === "blank" ||
    filterType === "notBlank"
  ) {
    return undefined;
  }

  const raw = String(m.filter ?? "").trim().toLowerCase();
  if (!raw) return undefined;

  for (const entry of STATUS_ENTRIES) {
    if (entry.gridLabel.toLowerCase() === raw || entry.aliases?.includes(raw)) {
      return entry.key;
    }
  }

  if (raw.length >= 3 && (filterType === "contains" || filterType === "startsWith")) {
    const matches = STATUS_ENTRIES.filter((entry) => {
      const label = entry.gridLabel.toLowerCase();
      return filterType === "startsWith" ? label.startsWith(raw) : label.includes(raw);
    });
    if (matches.length === 1) {
      return matches[0].key;
    }
  }

  return undefined;
};

export const extractPositiveTextFilterQuery = (model: any): string | null | undefined => {
  if (!model) return null;
  const m = model as TextModelLike;
  if (Array.isArray(m.conditions)) return undefined;
  const filterType = m.type || "contains";
  if (
    filterType === "notEqual" ||
    filterType === "notContains" ||
    filterType === "blank" ||
    filterType === "notBlank"
  ) {
    return undefined;
  }
  const raw = String(m.filter ?? "").trim().toLowerCase();
  return raw || undefined;
};

export const getDesiredScheduledDateGridFilter = (
  activeStatusKey: string,
  schedRange?: GridDateRange | null
): DateModelLike | null => {
  const normalizedStatus = normalizeStatusKeyForGrid(activeStatusKey);
  if (normalizedStatus === "tomorrow") {
    const tomorrowStr = format(addDays(new Date(), 1), "yyyy-MM-dd");
    return {
      filterType: "date",
      type: "equals",
      dateFrom: tomorrowStr,
    };
  }
  if (!schedRange || (!schedRange.from && !schedRange.to)) {
    return null;
  }
  const { from, to } = schedRange;
  if (from && to) {
    if (from === to) {
      return {
        filterType: "date",
        type: "equals",
        dateFrom: from,
      };
    }
    return {
      filterType: "date",
      type: "inRange",
      dateFrom: from,
      dateTo: to,
    };
  }
  if (from) {
    return {
      filterType: "date",
      type: "greaterThan",
      dateFrom: format(subDays(parseISO(from), 1), "yyyy-MM-dd"),
    };
  }
  if (to) {
    return {
      filterType: "date",
      type: "lessThan",
      dateFrom: format(addDays(parseISO(to), 1), "yyyy-MM-dd"),
    };
  }
  return null;
};

export const resolveDateRangeFromGridModel = (model: any): GridDateRange | null | undefined => {
  if (!model) return null;
  const m = model as DateModelLike & { conditions?: DateModelLike[] };
  if (Array.isArray(m.conditions)) return undefined;

  const fromStr = normalizeGridDateStr(m.dateFrom);
  const toStr = normalizeGridDateStr(m.dateTo);

  if (m.type === "equals" && fromStr) {
    return { from: fromStr, to: fromStr };
  }
  if (m.type === "inRange" && fromStr && toStr) {
    return { from: fromStr, to: toStr };
  }
  if (m.type === "greaterThan" && fromStr) {
    return { from: format(addDays(parseISO(fromStr), 1), "yyyy-MM-dd") };
  }
  if (m.type === "lessThan" && fromStr) {
    return { to: format(subDays(parseISO(fromStr), 1), "yyyy-MM-dd") };
  }
  return undefined;
};

export const resolveEntityIdFromTextModel = <T>(
  model: any,
  items: T[],
  getLabels: (item: T) => Array<string | null | undefined>,
  getId: (item: T) => number | string | null | undefined
): string | null | undefined => {
  if (!model) return null;
  const m = model as TextModelLike;
  if (Array.isArray(m.conditions)) return undefined;

  const filterType = m.type || "contains";
  if (
    filterType === "notEqual" ||
    filterType === "notContains" ||
    filterType === "blank" ||
    filterType === "notBlank"
  ) {
    return undefined;
  }

  const query = String(m.filter ?? "").trim().toLowerCase();
  if (!query) return undefined;

  const normalizedItems = items
    .map((item) => {
      const id = getId(item);
      const labels = getLabels(item)
        .map((l) => (l || "").trim().toLowerCase())
        .filter((l) => l.length > 0 && l !== "-");
      return { id: id != null ? String(id) : null, labels };
    })
    .filter((entry) => entry.id !== null && entry.labels.length > 0);

  if (filterType === "equals") {
    const exactMatches = normalizedItems.filter((entry) =>
      entry.labels.some((label) => label === query)
    );
    return exactMatches.length === 1 ? exactMatches[0].id : undefined;
  }

  if (filterType === "contains" || filterType === "startsWith" || filterType === "endsWith") {
    const exactMatches = normalizedItems.filter((entry) =>
      entry.labels.some((label) => label === query)
    );
    if (exactMatches.length === 1) {
      return exactMatches[0].id;
    }
    if (query.length >= 2) {
      const partialMatches = normalizedItems.filter((entry) =>
        entry.labels.some((label) => {
          if (filterType === "startsWith") return label.startsWith(query);
          if (filterType === "endsWith") return label.endsWith(query);
          return label.includes(query);
        })
      );
      if (partialMatches.length === 1) {
        return partialMatches[0].id;
      }
    }
  }

  return undefined;
};

export const areTextModelsEquivalent = (a: any, b: any): boolean => {
  if (!a && !b) return true;
  if (!a || !b) return false;
  if (Array.isArray(a.conditions) || Array.isArray(b.conditions)) {
    if (!Array.isArray(a.conditions) || !Array.isArray(b.conditions)) return false;
    if (a.operator !== b.operator || a.conditions.length !== b.conditions.length) return false;
    return a.conditions.every(
      (c: any, idx: number) =>
        c?.type === b.conditions[idx]?.type && c?.filter === b.conditions[idx]?.filter
    );
  }
  return (
    (a.type || "contains") === (b.type || "contains") &&
    String(a.filter ?? "") === String(b.filter ?? "")
  );
};

export const areDateModelsEquivalent = (a: any, b: any): boolean => {
  if (!a && !b) return true;
  if (!a || !b) return false;
  if (Array.isArray(a.conditions) || Array.isArray(b.conditions)) return false;
  return (
    a.type === b.type &&
    normalizeGridDateStr(a.dateFrom) === normalizeGridDateStr(b.dateFrom) &&
    normalizeGridDateStr(a.dateTo) === normalizeGridDateStr(b.dateTo)
  );
};
