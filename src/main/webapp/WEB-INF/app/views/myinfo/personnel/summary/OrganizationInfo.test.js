import React from "react";
import { render, screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import OrganizationInfo from "./OrganizationInfo";

const address = {
  addr1: "12 Example Ave",
  addr2: "Suite 5",
  city: "Springfield",
  state: "NY",
  zip5: "12345",
};

describe("OrganizationInfo", () => {
  it.each([
    ["every part", "12 Example Ave, Suite 5, Springfield, NY 12345", address],
    [
      "no addr2",
      "12 Example Ave, Springfield, NY 12345",
      { ...address, addr2: "" },
    ],
    [
      "no addr2 or city",
      "12 Example Ave, NY 12345",
      { ...address, addr2: "", city: null },
    ],
  ])("shows a work address with %s as %s", (_, expected, workAddress) => {
    render(<OrganizationInfo emp={{ workAddress }} transactions={{}} />);

    const row = screen.getByRole("row", { name: /^Work Address/ });
    expect(within(row).getAllByRole("cell")[1].textContent).toBe(expected);
  });
});
