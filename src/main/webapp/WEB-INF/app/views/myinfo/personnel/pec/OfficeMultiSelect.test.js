import React from "react";
import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { afterEach, expect, it, vi } from "vitest";
import OfficeMultiSelect from "./OfficeMultiSelect";

afterEach(() => vi.unstubAllGlobals());

it("names the button that opens the office list after the Offices label", async () => {
  vi.stubGlobal(
    "fetch",
    vi.fn().mockResolvedValue({ ok: true, json: async () => ({ result: [] }) }),
  );

  render(
    <QueryClientProvider client={new QueryClient()}>
      <OfficeMultiSelect onChange={() => {}} />
    </QueryClientProvider>,
  );

  expect(
    await screen.findByRole("button", { name: "Offices" }),
  ).toBeInTheDocument();
});
