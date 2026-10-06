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
 * Validates standard 10-digit mobile number format.
 */
export const phoneNumber = (message = "Please enter a valid 10-digit phone number") => {
  return (value: any) => {
    if (!value) return undefined;
    const cleaned = String(value).replace(/[\s\-()]/g, "");
    const phoneRegex = /^[0-9]{10}$/;
    return phoneRegex.test(cleaned) ? undefined : message;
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

/**
 * Form-level validator for AssignAuditors form.
 * Ensures either internal employee(s) or a vendor is chosen, and vendor has variables selected.
 */
export const validateAssignAuditors = (values: {
  employeeIds?: any[];
  vendorId?: any;
  variableIds?: any[];
}) => {
  const errors: Record<string, string> = {};
  const hasEmployees = Boolean(values?.employeeIds && values.employeeIds.length > 0);
  const hasVendor = Boolean(values?.vendorId && String(values.vendorId).trim() !== "");
  const hasVariables = Boolean(values?.variableIds && values.variableIds.length > 0);

  if (!hasEmployees && !hasVendor) {
    errors.employeeIds = "Assign either internal employee(s) or a vendor.";
    errors.vendorId = "Assign either internal employee(s) or a vendor.";
  }

  if (hasVendor && !hasVariables) {
    errors.variableIds = "Please select at least one variable auditor for the chosen vendor.";
  }

  return errors;
};
