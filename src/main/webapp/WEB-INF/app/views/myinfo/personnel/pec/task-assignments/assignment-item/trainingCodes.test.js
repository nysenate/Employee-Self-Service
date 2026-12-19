import React from "react";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { afterEach, expect, it, vi } from "vitest";
import VideoCodeEntryForm from "./video-assignment/VideoCodeEntryForm";
import EthicsLiveCodeEntryForm from "./ethics-live-assignment/EthicsLiveCodeEntryForm";

vi.mock("app/hooks/useRequireAuthedUser", () => ({
  default: () => ({ data: { employeeId: 1 } }),
}));

afterEach(() => vi.unstubAllGlobals());

const forms = [
  ["video", VideoCodeEntryForm],
  ["live ethics", EthicsLiveCodeEntryForm],
];

function submitCodes(Form, firstCode, secondCode) {
  const fetch = vi.fn(async () => ({
    ok: false,
    status: 400,
    json: async () => ({ errorCode: "INVALID_PEC_CODE" }),
  }));
  vi.stubGlobal("fetch", fetch);
  render(
    <QueryClientProvider client={new QueryClient()}>
      <Form taskId={6} onSuccess={vi.fn()} />
    </QueryClientProvider>,
  );
  if (Form === EthicsLiveCodeEntryForm) {
    fireEvent.change(screen.getByLabelText("Training Date"), {
      target: { value: "2026-01-07" },
    });
  }
  fireEvent.change(screen.getByLabelText("First Code"), {
    target: { value: firstCode },
  });
  fireEvent.change(screen.getByLabelText("Second Code"), {
    target: { value: secondCode },
  });
  fireEvent.click(screen.getByRole("button", { name: "Submit" }));
  return fetch;
}

it.each(forms)(
  "posts %s codes without surrounding spaces",
  async (_name, Form) => {
    const fetch = submitCodes(Form, " AAAAA1 ", " BBBBB2 ");
    await waitFor(() => expect(fetch).toHaveBeenCalled());
    expect(JSON.parse(fetch.mock.calls[0][1].body).codes).toEqual([
      "AAAAA1",
      "BBBBB2",
    ]);
  },
);

it.each(forms)(
  "treats a %s code of only spaces as missing",
  async (_name, Form) => {
    const fetch = submitCodes(Form, "   ", "BBBBB2");
    expect(await screen.findByText("First code is required")).toBeVisible();
    expect(fetch).not.toHaveBeenCalled();
  },
);
