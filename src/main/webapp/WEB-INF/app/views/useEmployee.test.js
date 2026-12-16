import React from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { ErrorBoundary } from "react-error-boundary";
import { afterEach, describe, expect, it, vi } from "vitest";
import { useEmployee } from "./useEmployee";

afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

function failEveryEmployeeRequest() {
  const fetchMock = vi.fn().mockResolvedValue({
    ok: false,
    status: 500,
    statusText: "Internal Server Error",
    json: async () => ({ message: "forced" }),
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

function Employee({ args }) {
  const employee = useEmployee(...args);
  if (employee.isPending) {
    return <p>Loading employee</p>;
  }
  if (employee.isError) {
    return <p>Page without the details</p>;
  }
  return <p>{employee.data.fullName}</p>;
}

// Keeps TanStack's default of 3 retries, as the app's query client does. Only the delay is cut.
function renderEmployee(args) {
  const client = new QueryClient({
    defaultOptions: { queries: { retryDelay: 0 } },
  });
  render(
    <QueryClientProvider client={client}>
      <ErrorBoundary fallback={<p>Something went wrong</p>}>
        <Employee args={args} />
      </ErrorBoundary>
    </QueryClientProvider>,
  );
}

describe("useEmployee", () => {
  it("shows the error page once the normal retries fail", async () => {
    vi.spyOn(console, "error").mockImplementation(() => {});
    const fetchMock = failEveryEmployeeRequest();

    renderEmployee([5290]);

    expect(await screen.findByText("Something went wrong")).toBeVisible();
    expect(fetchMock).toHaveBeenCalledTimes(4);
  });

  it("asks once and keeps the page when the caller can do without the details", async () => {
    const fetchMock = failEveryEmployeeRequest();

    renderEmployee([5290, true, false]);

    expect(await screen.findByText("Page without the details")).toBeVisible();
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });
});
