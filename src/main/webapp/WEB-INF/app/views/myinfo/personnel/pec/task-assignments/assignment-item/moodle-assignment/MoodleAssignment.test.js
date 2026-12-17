import React from "react";
import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { expect, it } from "vitest";
import MoodleAssignment from "app/views/myinfo/personnel/pec/task-assignments/assignment-item/moodle-assignment/MoodleAssignment";

it("separates the completion date from the sentence with a space", () => {
  render(
    <MemoryRouter>
      <MoodleAssignment
        assignment={{
          completed: true,
          timestamp: "2015-12-14T00:00:00",
          task: { title: "Introduction to Ethics" },
        }}
      />
    </MemoryRouter>,
  );

  expect(
    screen.getByText(
      "Records indicate you completed the Introduction to Ethics training on or before December 14, 2015",
    ),
  ).toBeVisible();
});
