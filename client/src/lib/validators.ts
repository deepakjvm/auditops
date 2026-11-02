import { isAfter, parseISO, startOfToday } from "date-fns";

/**
 * Validates that a date value is strictly in the future (after today).
 */
export const futureDate = (message = "Date must be in the future") => {
  return (value: any) => {
    if (!value) return undefined;
    try {
      const date = typeof value === "string" ? parseISO(value) : new Date(value);
      if (isNaN(date.getTime())) return "Invalid date";
      return isAfter(date, startOfToday()) ? undefined : message;
    } catch {
      return "Invalid date";
    }
  };
};

/**
 * Validates standard 10-digit mobile number format (supports optional +91/91 country code prefix).
 */
export const phoneNumber = (message = "Please enter a valid 10-digit phone number") => {
  return (value: any) => {
    if (!value) return undefined;
    const cleaned = String(value).replace(/[\s\-()+]/g, "");
    const digits = cleaned.length === 12 && cleaned.startsWith("91") ? cleaned.slice(2) : cleaned;
    const phoneRegex = /^[0-9]{10}$/;
    return phoneRegex.test(digits) ? undefined : message;
  };
};

/**
 * Validates that a numeric value is strictly greater than 0.
 */
export const positiveNumber = (message = "Must be greater than 0") => {
  return (value: any) => {
    if (value === undefined || value === null || value === "") return undefined;
    const num = Number(value);
    if (isNaN(num)) return "Must be a valid number";
    return num > 0 ? undefined : message;
  };
};

/**
 * Validates that a PI number contains valid alphanumeric characters.
 */
export const piNumberFormat = (message = "PI number must contain alphanumeric characters") => {
  return (value: any) => {
    if (!value) return undefined;
    const str = String(value).trim();
    if (!/[A-Za-z0-9]/.test(str)) {
      return message;
    }
    return undefined;
  };
};
