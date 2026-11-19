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

/**
 * Parses a date string or Date object. If the string is in ISO format
 * without an explicit timezone (e.g. "2026-11-19T09:24:00" stored in UTC by the server),
 * appends "Z" so it is parsed as UTC/GMT before conversion to Indian Standard Time (IST).
 */
export function parseAsUtc(dateInput: string | Date | null | undefined): Date | null {
  if (!dateInput) return null;
  if (dateInput instanceof Date) return isNaN(dateInput.getTime()) ? null : dateInput;
  let s = String(dateInput).trim();
  if (!s) return null;
  if (!s.endsWith("Z") && !/[+-]\d{2}(:?\d{2})?$/.test(s)) {
    s += "Z";
  }
  const d = new Date(s);
  return isNaN(d.getTime()) ? null : d;
}

/**
 * Formats a date/timestamp in Indian Standard Time (IST, Asia/Kolkata).
 * Example output: "02:54 PM, 19 Nov" or "02:54 PM, 19 Nov 2026".
 */
export function formatIndianDateTime(
  dateInput: string | Date | null | undefined,
  includeYear: boolean = false
): string {
  const d = parseAsUtc(dateInput);
  if (!d) return "—";
  const timeStr = d
    .toLocaleTimeString("en-IN", {
      timeZone: "Asia/Kolkata",
      hour: "2-digit",
      minute: "2-digit",
      hour12: true,
    })
    .toUpperCase();
  const dateStr = d.toLocaleDateString("en-IN", {
    timeZone: "Asia/Kolkata",
    day: "numeric",
    month: "short",
    ...(includeYear ? { year: "numeric" } : {}),
  });
  return `${timeStr}, ${dateStr}`;
}

/**
 * Formats a date/timestamp with date first in Indian Standard Time (IST, Asia/Kolkata).
 * Example output: "19 Nov, 2:54 PM" or "19 Nov 2026, 2:54 PM".
 */
export function formatIndianDateWithTime(
  dateInput: string | Date | null | undefined,
  includeYear: boolean = false
): string {
  const d = parseAsUtc(dateInput);
  if (!d) return "—";
  const timeStr = d
    .toLocaleTimeString("en-IN", {
      timeZone: "Asia/Kolkata",
      hour: "numeric",
      minute: "2-digit",
      hour12: true,
    })
    .toUpperCase();
  const dateStr = d.toLocaleDateString("en-IN", {
    timeZone: "Asia/Kolkata",
    day: "numeric",
    month: "short",
    ...(includeYear ? { year: "numeric" } : {}),
  });
  return `${dateStr}, ${timeStr}`;
}
