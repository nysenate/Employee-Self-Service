import React from "react";
import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { afterEach, describe, expect, it, vi } from "vitest";
import NotificationProvider from "app/components/NotificationProvider";
import ToDoReporting from "./to-do-reporting/ToDoReporting";
import ToDoAssignment from "./to-do-assignment/ToDoAssignment";

afterEach(() => vi.unstubAllGlobals());

const REPORTING_SEARCH = "/api/v1/personnel/task/assignments";
const ASSIGNMENT_SEARCH = "/api/v1/personnel/task/emp/assignSearch";

const employee = {
  employeeId: 1,
  lastName: "Abanur",
  firstName: "Munye",
  initial: "J",
  fullName: "Munye J Abanur",
  respCtr: { respCenterHead: { name: "Senate Office" } },
};

// Answers every search with one employee out of 25, so each list has 3 pages.
const responses = {
  "/api/v1/personnel/task": {
    tasks: [{ taskId: 1, title: "Ethics", active: true }],
  },
  "/api/v1/respctr/head/search": { result: [] },
  [REPORTING_SEARCH]: {
    total: 25,
    result: [
      {
        employee,
        completionStatus: "ALL_OUTSTANDING",
        incompleteCount: 1,
        incompleteAssignments: [],
        obsoleteAssignments: [],
        completedAssignments: [],
      },
    ],
  },
  [ASSIGNMENT_SEARCH]: {
    total: 25,
    result: [{ employee, tasks: [{ taskId: 1 }] }],
  },
};

function renderPage(Page) {
  const fetchMock = vi.fn((url) => {
    const body = responses[new URL(url, "http://localhost").pathname];
    return Promise.resolve({
      ok: !!body,
      status: body ? 200 : 404,
      json: async () => body ?? {},
    });
  });
  vi.stubGlobal("fetch", fetchMock);
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  render(
    <QueryClientProvider client={client}>
      <NotificationProvider>
        <Page />
      </NotificationProvider>
    </QueryClientProvider>,
  );
  return fetchMock;
}

/** The parameters of the last search the page sent. */
function lastSearch(fetchMock, path) {
  const urls = fetchMock.mock.calls
    .map(([url]) => new URL(url, "http://localhost"))
    .filter((url) => url.pathname === path);
  return urls.at(-1)?.searchParams;
}

const header = (name) => screen.getByRole("columnheader", { name });
const sortButton = (name) => within(header(name)).getByRole("button");

// The sort AngularJS sends for each column: the column first, then a tie-breaker.
const name = ["Name", ["NAME:ASC", "OFFICE:ASC"], ["NAME:DESC", "OFFICE:DESC"]];
const office = [
  "Office",
  ["OFFICE:ASC", "NAME:ASC"],
  ["OFFICE:DESC", "NAME:DESC"],
];
const unassigned = [
  "Unassigned/ Active",
  ["COMPLETED:ASC", "NAME:ASC"],
  ["COMPLETED:DESC", "NAME:DESC"],
];

describe.each([
  ["To-Do Reporting", ToDoReporting, REPORTING_SEARCH, [name, office]],
  [
    "To-Do Assignment",
    ToDoAssignment,
    ASSIGNMENT_SEARCH,
    [unassigned, name, office],
  ],
])("%s", (_page, Page, searchPath, columns) => {
  it.each(columns)(
    "sorts by %s ascending, then descending, then back to the default order",
    async (column, ascending, descending) => {
      const fetchMock = renderPage(Page);
      await screen.findByRole("table");
      const sort = () => lastSearch(fetchMock, searchPath).getAll("sort");
      expect(sort()).toEqual([]);
      expect(header(column)).toHaveAttribute("aria-sort", "none");

      fireEvent.click(sortButton(column));
      await waitFor(() => expect(sort()).toEqual(ascending));
      expect(header(column)).toHaveAttribute("aria-sort", "ascending");

      fireEvent.click(sortButton(column));
      await waitFor(() => expect(sort()).toEqual(descending));
      expect(header(column)).toHaveAttribute("aria-sort", "descending");

      fireEvent.click(sortButton(column));
      await waitFor(() => expect(sort()).toEqual([]));
      expect(header(column)).toHaveAttribute("aria-sort", "none");
    },
  );

  it("goes back to page 1 when the sort changes", async () => {
    const fetchMock = renderPage(Page);
    await screen.findByRole("table");
    fireEvent.click(screen.getAllByRole("button", { name: "Go to page 2" })[0]);
    await waitFor(() =>
      expect(lastSearch(fetchMock, searchPath).get("offset")).toBe("11"),
    );

    fireEvent.click(sortButton("Name"));
    await waitFor(() =>
      expect(lastSearch(fetchMock, searchPath).getAll("sort")).toEqual([
        "NAME:ASC",
        "OFFICE:ASC",
      ]),
    );
    expect(lastSearch(fetchMock, searchPath).get("offset")).toBe("1");
  });
});

describe("To-Do Reporting", () => {
  it("does not offer a sort on Remaining, which no server sort key orders by", async () => {
    renderPage(ToDoReporting);
    await screen.findByRole("table");
    expect(
      within(header("Remaining")).queryByRole("button"),
    ).not.toBeInTheDocument();
    expect(header("Remaining")).not.toHaveAttribute("aria-sort");
  });

  it("downloads the CSV in the chosen order", async () => {
    renderPage(ToDoReporting);
    await screen.findByRole("table");
    const csvSort = () =>
      new URL(
        screen.getByRole("link", { name: "Download results as CSV" }).href,
      ).searchParams.getAll("sort");
    expect(csvSort()).toEqual([]);

    fireEvent.click(sortButton("Office"));
    await waitFor(() => expect(csvSort()).toEqual(["OFFICE:ASC", "NAME:ASC"]));
  });
});
