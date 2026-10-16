import { addDays, differenceInCalendarDays, format, parseISO } from "date-fns";

export const isNightShiftAudit = (
  shift?: string | null,
  timeFrom?: string | null,
  timeTo?: string | null
): boolean => {
  if (shift === "NIGHT_SHIFT" || (shift && String(shift).toLowerCase().includes("night"))) {
    return true;
  }
  if (timeFrom && timeTo && timeTo < timeFrom) {
    return true;
  }
  return false;
};

/**
 * Returns the number of calendar days between today and the audit's effective end date.
 * For night shifts, the audit lasts till the next day of scheduled date.
 * Returns 0 if scheduled date is today or in the future.
 */
export const getOverdueDays = (
  scheduledDate?: string | null,
  shift?: string | null,
  timeFrom?: string | null,
  timeTo?: string | null
): number => {
  if (!scheduledDate) return 0;
  try {
    const isNight = isNightShiftAudit(shift, timeFrom, timeTo);
    const parsedDate = parseISO(scheduledDate);
    const effectiveEndDate = isNight ? addDays(parsedDate, 1) : parsedDate;
    const diff = differenceInCalendarDays(new Date(), effectiveEndDate);
    return diff > 0 ? diff : 0;
  } catch {
    return 0;
  }
};

/**
 * Returns true if the audit has been overdue 3 days or more past its completion date (diff >= 3).
 * Used to warn auditors of severely overdue audits.
 */
export const isCriticalOverdue = (
  scheduledDate?: string | null,
  shift?: string | null,
  timeFrom?: string | null,
  timeTo?: string | null
): boolean => {
  return getOverdueDays(scheduledDate, shift, timeFrom, timeTo) >= 3;
};

/**
 * Returns true if the audit is scheduled for today or is a night shift concluding today.
 */
export const isDueToday = (
  scheduledDate?: string | null,
  status?: string | null,
  shift?: string | null,
  timeFrom?: string | null,
  timeTo?: string | null
): boolean => {
  if (status === "TODAY") return true;
  if (!scheduledDate) return false;
  const todayStr = format(new Date(), "yyyy-MM-dd");
  if (scheduledDate === todayStr) return true;
  if (isNightShiftAudit(shift, timeFrom, timeTo)) {
    try {
      const nextDayStr = format(addDays(parseISO(scheduledDate), 1), "yyyy-MM-dd");
      if (nextDayStr === todayStr) return true;
    } catch {
      // fallback
    }
  }
  return false;
};
