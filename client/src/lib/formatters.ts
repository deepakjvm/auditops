export type StockistType = "SUPER_STOCKIST" | "SUB_STOCKIST" | (string & {});

export const STOCKIST_TYPE_LABELS: Record<string, string> = {
  SUB_STOCKIST: "Sub-stockist",
  SUPER_STOCKIST: "Super-stockist",
};

/**
 * Formats a stockist type enum value to human-readable label.
 * Maps SUB_STOCKIST -> "Sub-stockist" and SUPER_STOCKIST -> "Super-stockist".
 */
export function formatStockistType(type?: string | null): string {
  if (!type) return "-";
  const normalized = type.toUpperCase().replace(/[-\s]+/g, "_");
  return STOCKIST_TYPE_LABELS[normalized] ?? STOCKIST_TYPE_LABELS[type] ?? type;
}
