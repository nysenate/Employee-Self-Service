import NotificationProvider from "app/components/NotificationProvider";
import React from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import AlertInfoForm from "./AlertInfoForm";

afterEach(() => vi.unstubAllGlobals());

const alertInfo = {
  empId: 1,
  workEmail: "work@example.com",
  mobileOptions: "Both calls and texts",
  alternateOptions: "Both calls and texts",
};

function refusal(status, body) {
  return {
    ok: false,
    status,
    statusText: "Refused",
    json: async () => body ?? Promise.reject(new SyntaxError("not JSON")),
  };
}

function invalidAlertInfo(alertErrorCode, alertErrorData) {
  return refusal(400, {
    success: false,
    errorCode: "INVALID_ALERT_INFO",
    errorData: { alertErrorCode, alertErrorData, alertInfo },
  });
}

async function savePersonalEmail(address, answer) {
  vi.stubGlobal("fetch", vi.fn(answer));
  render(
    <NotificationProvider>
      <QueryClientProvider client={new QueryClient()}>
        <AlertInfoForm alertInfo={alertInfo} />
      </QueryClientProvider>
    </NotificationProvider>,
  );
  const input = screen.getByLabelText("Personal");
  fireEvent.change(input, { target: { value: address } });
  fireEvent.blur(input);
  const save = screen.getByRole("button", { name: "Save" });
  await waitFor(() => expect(save).toBeEnabled());
  fireEvent.click(save);
  return screen.findByRole("alert");
}

describe("AlertInfoForm save refused", () => {
  it("names the email address the server refused", async () => {
    const address = "someone@example.com.invalid";
    const alert = await savePersonalEmail(address, async () =>
      invalidAlertInfo("INVALID_EMAIL", address),
    );

    expect(alert).toHaveTextContent("Invalid email address");
    expect(alert).toHaveTextContent(
      `The email address ${address} is not valid. Correct it and save again.`,
    );
    expect(alert).not.toHaveTextContent("Please try again");
  });

  it("shows the refused address as text, not markup", async () => {
    const answered = "<b>someone</b>@example.com.invalid";
    const alert = await savePersonalEmail("someone@example.com", async () =>
      invalidAlertInfo("INVALID_EMAIL", answered),
    );

    expect(alert).toHaveTextContent(answered);
    expect(alert.querySelector("b")).toBeNull();
  });

  it.each([
    ["a server error", async () => refusal(500)],
    ["a network failure", async () => Promise.reject(new TypeError("down"))],
    [
      "another alert info error",
      async () => invalidAlertInfo("DUPLICATE_EMAIL", "someone@example.com"),
    ],
  ])("keeps the generic message for %s", async (_, answer) => {
    const alert = await savePersonalEmail("someone@example.com", answer);

    expect(alert).toHaveTextContent(
      "Unable to save emergency contact information",
    );
    expect(alert).toHaveTextContent(
      "Please try again. Your changes have been preserved.",
    );
  });
});
