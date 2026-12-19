import React from "react";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, expect, it, vi } from "vitest";
import LoginForm from "app/views/login/LoginForm";
import loginUser from "app/views/login/loginUser";

vi.mock("app/views/login/loginUser", () => ({ default: vi.fn() }));

afterEach(() => {
  vi.resetAllMocks();
});

function enterCredentials(container, username, password) {
  fireEvent.change(container.querySelector('input[name="username"]'), {
    target: { value: username },
  });
  fireEvent.change(container.querySelector('input[name="password"]'), {
    target: { value: password },
  });
  fireEvent.click(screen.getByRole("button", { name: "Login" }));
}

it("submits corrected credentials after a failed login", async () => {
  loginUser
    .mockRejectedValueOnce(new Error("Invalid username or password."))
    // Left pending so that the successful login does not navigate away.
    .mockReturnValueOnce(new Promise(() => {}));

  const { container } = render(<LoginForm setState={() => {}} />);

  enterCredentials(container, "jdoe", "wrong");
  expect(
    await screen.findByText("Invalid username or password."),
  ).toBeInTheDocument();

  enterCredentials(container, "jdoe", "right");
  await waitFor(() => expect(loginUser).toHaveBeenCalledTimes(2));
  expect(loginUser).toHaveBeenLastCalledWith("jdoe", "right");
  expect(
    screen.queryByText("Invalid username or password."),
  ).not.toBeInTheDocument();
});
