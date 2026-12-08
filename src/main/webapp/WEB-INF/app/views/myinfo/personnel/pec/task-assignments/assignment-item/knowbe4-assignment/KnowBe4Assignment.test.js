import React from "react";
import { cleanup, render, screen } from "@testing-library/react";
import { MemoryRouter, Outlet, Route, Routes } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import MyInfoRouter from "app/views/myinfo/MyInfoRouter";

const state = vi.hoisted(() => ({ assignment: null }));

vi.mock("app/hooks/useRequireAuthedUser", () => ({
  default: () => ({ data: { employeeId: 1 }, isPending: false }),
}));
vi.mock("app/components/AppLayout", () => ({ default: () => <Outlet /> }));
vi.mock(
  "app/views/myinfo/personnel/pec/useTaskAssignment",
  async (importOriginal) => ({
    ...(await importOriginal()),
    useTaskAssignment: (empId, taskId) => ({
      data: taskId === 7 ? state.assignment : undefined,
      isPending: false,
    }),
    useTaskAssignments: () => ({ data: [state.assignment], isPending: false }),
  }),
);

function setAssignment(completed) {
  state.assignment = {
    taskId: 7,
    active: true,
    completed,
    timestamp: completed ? "2026-05-01T10:00:00" : null,
    task: {
      taskId: 7,
      taskType: "KNOWBE4_COURSE",
      title: "Cyber 2026",
      url: "https://training.example.com/course",
      active: true,
    },
  };
}

function renderAt(path) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/myinfo/*" element={<MyInfoRouter />} />
      </Routes>
    </MemoryRouter>,
  );
}

const courseLink = () =>
  screen.queryByRole("link", { name: "Cybersecurity Training Course" });

describe("KnowBe4 assignments", () => {
  beforeEach(() => setAssignment(false));
  afterEach(cleanup);

  it.each([
    "/myinfo/personnel/tasks/assignments/7",
    "/myinfo/personnel/todo/knowbe4course/7",
  ])("links to the course when incomplete at %s", (path) => {
    renderAt(path);
    expect(courseLink()?.getAttribute("href")).toBe(
      "https://training.example.com/course",
    );
  });

  it("shows the completion date when completed", () => {
    setAssignment(true);
    renderAt("/myinfo/personnel/tasks/assignments/7");
    expect(screen.getByText(/before May 1, 2026/)).toBeTruthy();
    expect(courseLink()).toBeNull();
  });

  it.each(["/myinfo/personnel/tasks/assignments", "/myinfo/personnel/todo"])(
    "is listed with an action verb at %s",
    (path) => {
      renderAt(path);
      expect(
        screen.getByRole("link", { name: "Complete: Cyber 2026" }),
      ).toBeTruthy();
    },
  );
});
