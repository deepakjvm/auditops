/**
 * Shared AG Grid date filter comparator and filterParams.
 * Parses ISO date or datetime strings ("yyyy-MM-dd" or "yyyy-MM-ddTHH:mm:ss")
 * into local midnight Dates and makes "Between" (inRange) filtering inclusive.
 */
export const agDateFilterComparator = (
  filterLocalDateAtMidnight: Date,
  cellValue: string | null | undefined
): number => {
  if (!cellValue) return -1;
  const raw = String(cellValue).trim();
  if (!raw || raw === "-") return -1;
  const dateStr = raw.split("T")[0];
  const [year, month, day] = dateStr.split("-").map(Number);
  if (!year || !month || !day) return -1;
  const cellDate = new Date(year, month - 1, day);
  if (cellDate.getTime() === filterLocalDateAtMidnight.getTime()) {
    return 0;
  }
  return cellDate < filterLocalDateAtMidnight ? -1 : 1;
};

export const agDateFilterParams = {
  comparator: agDateFilterComparator,
  inRangeInclusive: true,
};
