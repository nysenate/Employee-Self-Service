import { describe, expect, it } from "vitest";
import { isoToNumericDate } from "app/utils/dateUtils";

describe("isoToNumericDate", () => {
  it("pads the month and day and shows four digits of the year", () => {
    expect(isoToNumericDate("2003-04-07 00:00:00")).toBe("04/07/2003");
  });

  it("returns an empty string for a value that is not a date", () => {
    expect(isoToNumericDate("not a date")).toBe("");
  });
});
