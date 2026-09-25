import { differenceInCalendarDays, parseISO } from "date-fns";

/**
 * Returns the number of calendar days between today and the audit's scheduled date.
 * 0 = today, 1 = tomorrow, 2 = day after tomorrow, etc.
 * Returns null if scheduledDate is missing or invalid.
 */
export const getScheduledDaysDiff = (
  scheduledDate?: string | null
): number | null => {
  if (!scheduledDate) return null;
  try {
    return differenceInCalendarDays(parseISO(scheduledDate), new Date());
  } catch {
    return null;
  }
};

/**
 * Returns true if the audit is scheduled for tomorrow or the day after tomorrow (diff is 1 or 2).
 */
export const isTomorrowOrDayAfter = (
  scheduledDate?: string | null
): boolean => {
  const diff = getScheduledDaysDiff(scheduledDate);
  return diff === 1 || diff === 2;
};
