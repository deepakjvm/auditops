import { describe, expect, test } from "vitest";
import { formatStockistType } from "./formatters";

describe("formatStockistType", () => {
  test("should format SUB_STOCKIST to Sub-stockist", () => {
    expect(formatStockistType("SUB_STOCKIST")).toBe("Sub-stockist");
  });

  test("should format SUPER_STOCKIST to Super-stockist", () => {
    expect(formatStockistType("SUPER_STOCKIST")).toBe("Super-stockist");
  });

  test("should handle case-insensitive or delimited inputs", () => {
    expect(formatStockistType("sub_stockist")).toBe("Sub-stockist");
    expect(formatStockistType("Sub stockist")).toBe("Sub-stockist");
    expect(formatStockistType("Sub-stockist")).toBe("Sub-stockist");
    expect(formatStockistType("super_stockist")).toBe("Super-stockist");
  });

  test("should return '-' for null or undefined or empty input", () => {
    expect(formatStockistType(null)).toBe("-");
    expect(formatStockistType(undefined)).toBe("-");
    expect(formatStockistType("")).toBe("-");
  });

  test("should return raw string for unknown type", () => {
    expect(formatStockistType("OTHER_TYPE")).toBe("OTHER_TYPE");
  });
});
