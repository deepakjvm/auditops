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

/**
 * Form-level validator for AssignAuditors form.
 * Ensures time window is valid, at least one auditor type (employees, freelancers, vendors)
 * is selected, and vendors match vendor agents.
 */
export const validateAssignAuditors = (
  values: {
    employeeIds?: any[];
    vendorId?: any;
    vendorIds?: any[];
    variableIds?: any[];
    freelancerIds?: any[];
    timeFrom?: string;
    timeTo?: string;
  },
  variableVendorMap?: Map<string | number, string | number> | Record<string | number, string | number>
) => {
  const errors: Record<string, string> = {};

  if (!values?.timeFrom || String(values.timeFrom).trim() === "") {
    errors.timeFrom = "Please enter arrival time.";
  }
  if (!values?.timeTo || String(values.timeTo).trim() === "") {
    errors.timeTo = "Please enter departure time.";
  } else if (values?.timeFrom && values.timeTo === values.timeFrom) {
    errors.timeTo = "Departure time cannot be the same as arrival time.";
  }

  const hasEmployees = Boolean(values?.employeeIds && values.employeeIds.length > 0);
  const hasFreelancers = Boolean(values?.freelancerIds && values.freelancerIds.length > 0);
  const vendorIds =
    values?.vendorIds && values.vendorIds.length > 0
      ? values.vendorIds
      : values?.vendorId && String(values.vendorId).trim() !== ""
      ? [values.vendorId]
      : [];
  const hasVendors = vendorIds.length > 0;
  const hasVariables = Boolean(values?.variableIds && values.variableIds.length > 0);

  if (!hasEmployees && !hasFreelancers && !hasVendors) {
    errors.employeeIds = "Assign either internal employee(s), freelancers, or a vendor.";
    errors.freelancerIds = "Assign either internal employee(s), freelancers, or a vendor.";
    errors.vendorIds = "Assign either internal employee(s), freelancers, or a vendor.";
  }

  if (hasVendors && !hasVariables) {
    errors.variableIds = "Please select at least one vendor agent for the chosen vendor(s).";
  } else if (hasVendors && variableVendorMap) {
    const representedVendors = new Set<string>();
    for (const varId of values?.variableIds || []) {
      const vVendor =
        variableVendorMap instanceof Map
          ? variableVendorMap.get(String(varId)) ?? variableVendorMap.get(Number(varId))
          : (variableVendorMap as any)[String(varId)] ?? (variableVendorMap as any)[Number(varId)];
      if (vVendor != null) {
        representedVendors.add(String(vVendor));
      }
    }
    const missingVendor = vendorIds.some((vId) => !representedVendors.has(String(vId)));
    if (missingVendor) {
      errors.variableIds = "Please select at least one vendor agent for each selected vendor.";
    }
  }

  if (hasVariables && !hasVendors) {
    errors.vendorIds = "Please select a vendor for the chosen vendor agent(s).";
  }

  return errors;
};
