import React from "react";
import { render, screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import PayrollInfo from "./PayrollInfo";

describe("PayrollInfo", () => {
  it("shows Continuous Service From as MM/DD/YYYY", () => {
    render(
      <PayrollInfo
        emp={{ payType: "RA" }}
        transactions={{ DTCONTSERV: { value: "2003-04-07 00:00:00" } }}
      />,
    );

    const row = screen.getByRole("row", { name: /^Continuous Service From/ });
    expect(
      within(row)
        .getAllByRole("cell")
        .map((cell) => cell.textContent),
    ).toEqual(["Continuous Service From", "04/07/2003"]);
  });
});
