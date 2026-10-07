export function formatCurrency(amount: number): string {
  if (amount == null || isNaN(amount)) return "₹0";
  const abs = Math.abs(amount);
  const sign = amount < 0 ? "-" : "";

  if (abs >= 10000000) {
    return `${sign}₹${(abs / 10000000).toFixed(2)} Cr`;
  }
  if (abs >= 100000) {
    return `${sign}₹${(abs / 100000).toFixed(2)} L`;
  }
  if (abs >= 1000) {
    return `${sign}₹${(abs / 1000).toFixed(1)} K`;
  }
  return `${sign}₹${abs.toLocaleString("en-IN")}`;
}

export function formatNumber(num: number): string {
  if (num == null || isNaN(num)) return "0";
  return num.toLocaleString("en-IN");
}

export function getCompletionBadgeVariant(rate: number): "default" | "secondary" | "outline" | "destructive" {
  if (rate >= 80) return "default";
  if (rate >= 50) return "secondary";
  return "outline";
}
