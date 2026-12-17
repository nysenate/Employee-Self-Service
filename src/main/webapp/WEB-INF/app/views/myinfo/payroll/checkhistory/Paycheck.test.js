import React from "react";
import { render, screen, within } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import Paycheck from "./Paycheck";

afterEach(() => vi.restoreAllMocks());

// Made-up amounts: only the check dates and pay periods matter here.
function summary(checks) {
  return {
    paychecks: checks.map(([checkDate, payPeriod]) => ({
      checkDate,
      payPeriod,
      grossIncome: 100,
      netIncome: 90,
      directDepositAmount: 90,
      checkAmount: 0,
      deductions: [{ code: 1, order: 1, description: "TEST", amount: 10 }],
    })),
    deductions: [{ code: 1, order: 1, description: "TEST" }],
    deductionTotals: { 1: 50 },
    grossIncomeTotal: 500,
    netIncomeTotal: 450,
    directDepositTotal: 450,
    checkAmountTotal: 0,
  };
}

// Check date and pay period of each row above the totals row.
function shownChecks() {
  const [, body] = screen.getAllByRole("rowgroup");
  return within(body)
    .getAllByRole("row")
    .slice(0, -1)
    .map((row) =>
      within(row)
        .getAllByRole("cell")
        .slice(0, 2)
        .map((cell) => cell.textContent),
    );
}

describe("Paycheck", () => {
  it("shows only the new year's checks after a year with two checks in one pay period", () => {
    const consoleError = vi.spyOn(console, "error");
    const { rerender } = render(
      <Paycheck
        summary={summary([
          ["2025-03-13", "25"],
          ["2025-03-27", "26"],
          ["2025-04-10", "01"],
          ["2025-04-17", "01"],
          ["2025-04-24", "02"],
        ])}
      />,
    );

    rerender(
      <Paycheck
        summary={summary([
          ["2024-03-28", "26"],
          ["2024-04-11", "01"],
          ["2024-04-25", "02"],
        ])}
      />,
    );

    expect(shownChecks()).toEqual([
      ["3/28/2024", "26"],
      ["4/11/2024", "01"],
      ["4/25/2024", "02"],
    ]);
    expect(
      consoleError.mock.calls.filter(([message]) =>
        String(message).includes("same key"),
      ),
    ).toEqual([]);
  });
});
