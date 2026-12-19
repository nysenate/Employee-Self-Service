import React from "react";
import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { afterEach, expect, it, vi } from "vitest";
import TrainingFilters from "./TrainingFilters";

afterEach(() => vi.unstubAllGlobals());

it("names the completion status select after its label", async () => {
  vi.stubGlobal(
    "fetch",
    vi.fn().mockResolvedValue({ ok: true, json: async () => ({ tasks: [] }) }),
  );

  render(
    <QueryClientProvider client={new QueryClient()}>
      <TrainingFilters
        state={{ taskActive: true, taskId: [], totalCompletion: "" }}
        dispatch={() => {}}
      />
    </QueryClientProvider>,
  );

  expect(
    await screen.findByRole("combobox", {
      name: "Completion Status for Selected Training(s)",
    }),
  ).toBeInTheDocument();
});
