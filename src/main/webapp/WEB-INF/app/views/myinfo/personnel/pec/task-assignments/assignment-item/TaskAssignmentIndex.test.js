import React from "react";
import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { afterEach, expect, it, vi } from "vitest";
import MyInfoRouter from "app/views/myinfo/MyInfoRouter";

afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

const assignmentPath = "/api/v1/personnel/task/assignment/7/1";
const pathOf = (url) => new URL(url, "http://localhost").pathname;

/** Answers the assignment with `assignmentStatus`; returns a count of its requests. */
function stubServer(assignmentStatus) {
  const answers = {
    "/api/v1/employees/me": [200, { result: { employeeId: 7 } }],
    "/api/v1/personnel/task/assignment/7": [200, { assignments: [] }],
    [assignmentPath]: [assignmentStatus, {}],
  };
  const fetch = vi.fn((url) => {
    const [status, body] = answers[pathOf(url)] ?? [404, {}];
    return Promise.resolve({
      ok: status === 200,
      status,
      json: async () => body,
    });
  });
  vi.stubGlobal("fetch", fetch);
  return () =>
    fetch.mock.calls.filter(([url]) => pathOf(url) === assignmentPath).length;
}

function renderTask() {
  // The app's QueryClient defaults (three retries), without the retry delay.
  const client = new QueryClient({
    defaultOptions: { queries: { retryDelay: 0 } },
  });
  render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={["/myinfo/personnel/tasks/assignments/1"]}>
        <Routes>
          <Route path="/myinfo/*" element={<MyInfoRouter />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

it("shows a not-found notice in the MyInfo page after one request for a task not assigned", async () => {
  const assignmentRequests = stubServer(404);
  renderTask();

  expect(
    await screen.findByRole("heading", { name: /not found/i }),
  ).toBeVisible();
  expect(assignmentRequests()).toBe(1);
  expect(screen.getByRole("link", { name: "Current Info" })).toBeVisible();
  expect(
    screen.queryByRole("heading", { name: "Something went wrong" }),
  ).not.toBeInTheDocument();
});

it("retries a server error and then shows the error page", async () => {
  vi.spyOn(console, "error").mockImplementation(() => {});
  const assignmentRequests = stubServer(500);
  renderTask();

  expect(
    await screen.findByRole("heading", { name: "Something went wrong" }),
  ).toBeVisible();
  expect(assignmentRequests()).toBe(4);
});
