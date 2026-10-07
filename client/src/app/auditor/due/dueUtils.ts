import { differenceInCalendarDays, format, parseISO } from "date-fns";

/**
 * Returns the number of calendar days between today and the scheduled date.
 * e.g., if today is 2026-09-23 and scheduledDate is 2026-09-20, returns 3.
 * Returns 0 if scheduled date is today or in the future.
 */
export const getOverdueDays = (scheduledDate?: string | null): number => {
  if (!scheduledDate) return 0;
  try {
    const diff = differenceInCalendarDays(new Date(), parseISO(scheduledDate));
    return diff > 0 ? diff : 0;
  } catch {
    return 0;
  }
};

/**
 * Returns true if the audit was scheduled 3 days or more ago (diff >= 3).
 * Used to warn auditors of severely overdue audits.
 */
export const isCriticalOverdue = (scheduledDate?: string | null): boolean => {
  return getOverdueDays(scheduledDate) >= 3;
};

/**
 * Returns true if the audit is scheduled for today.
 */
export const isDueToday = (
  scheduledDate?: string | null,
  status?: string | null
): boolean => {
  if (status === "TODAY") return true;
  if (!scheduledDate) return false;
  return scheduledDate === format(new Date(), "yyyy-MM-dd");
};
