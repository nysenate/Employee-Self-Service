import React from "react";
import { act, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { ErrorBoundary } from "react-error-boundary";
import { afterEach, expect, it, vi } from "vitest";
import MyInfoRouter from "app/views/myinfo/MyInfoRouter";
import NotificationProvider from "app/components/NotificationProvider";

afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

function server(url) {
  const { pathname } = new URL(url, "http://localhost");
  const body =
    pathname === "/api/v1/employees/me"
      ? { result: { employeeId: 7 } }
      : pathname === "/api/v1/alert-info"
        ? { result: { empId: 7 } }
        : null;
  return Promise.resolve({
    ok: body !== null,
    status: body ? 200 : 404,
    json: async () => body ?? {},
  });
}

/** The same server, but the assignment list request fails with a 500. */
function serverFailingAssignments(url) {
  const { pathname } = new URL(url, "http://localhost");
  return pathname === "/api/v1/personnel/task/assignment/7"
    ? Promise.resolve({ ok: false, status: 500, json: async () => ({}) })
    : server(url);
}

/** Renders MyInfo at `path` inside an app-wide error boundary, as index.js does. */
function renderMyInfo(path) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  render(
    <QueryClientProvider client={client}>
      <NotificationProvider>
        <MemoryRouter initialEntries={[path]}>
          <ErrorBoundary fallback={<p>The whole app failed</p>}>
            <Routes>
              <Route path="/myinfo/*" element={<MyInfoRouter />} />
            </Routes>
          </ErrorBoundary>
        </MemoryRouter>
      </NotificationProvider>
    </QueryClientProvider>,
  );
  return client;
}

it("keeps other MyInfo pages and the menu, without a badge, when the assignment list fails", async () => {
  const fetch = vi.fn(serverFailingAssignments);
  vi.stubGlobal("fetch", fetch);
  const client = renderMyInfo("/myinfo/personnel/emergency-alert-info");

  await waitFor(() =>
    expect(fetch).toHaveBeenCalledWith(
      "/api/v1/personnel/task/assignment/7?detail=true&activeOnly=true",
      expect.anything(),
    ),
  );
  await waitFor(() => expect(client.isFetching()).toBe(0));
  // Let React render the settled requests.
  await act(() => new Promise((resolve) => setTimeout(resolve, 10)));

  expect(screen.queryByText("The whole app failed")).not.toBeInTheDocument();
  expect(screen.getByLabelText("Home")).toBeVisible();
  expect(screen.getByRole("link", { name: "To-Do List" })).toBeVisible();
  expect(
    screen.queryByTitle("Personnel tasks needing attention"),
  ).not.toBeInTheDocument();
});

it("replaces only the To-Do List page with an error when its list fails", async () => {
  vi.spyOn(console, "error").mockImplementation(() => {});
  vi.stubGlobal("fetch", vi.fn(serverFailingAssignments));
  renderMyInfo("/myinfo/personnel/tasks/assignments");

  expect(await screen.findByText("Something went wrong")).toBeVisible();
  expect(screen.getByRole("link", { name: "Current Info" })).toBeVisible();
  expect(screen.queryByText("The whole app failed")).not.toBeInTheDocument();
});
