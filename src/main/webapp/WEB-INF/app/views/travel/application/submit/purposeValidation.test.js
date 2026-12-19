import { describe, expect, it } from "vitest";
import { cleanPurposeText, validatePurpose } from "./purposeValidation";

function draft(eventType, fields = {}) {
  return { amendment: { purposeOfTravel: { eventType, ...fields } } };
}

describe("validatePurpose", () => {
  it("requires an event type", () => {
    expect(validatePurpose(draft(null))).toEqual({
      eventType: "A purpose of travel is required.",
    });
  });

  it("uses event type flags for conditional requirements", () => {
    expect(
      validatePurpose(
        draft({ displayName: "Forum", requiresName: true }, { eventName: " " }),
      ),
    ).toHaveProperty("eventName");
    expect(
      validatePurpose(
        draft(
          { displayName: "Other", requiresAdditionalPurpose: true },
          { additionalPurpose: " " },
        ),
      ),
    ).toHaveProperty("additionalPurpose");
  });

  it("accepts valid named and other purposes", () => {
    expect(
      validatePurpose(
        draft(
          { displayName: "Forum", requiresName: true },
          { eventName: "Budget forum" },
        ),
      ),
    ).toEqual({});
    expect(
      validatePurpose(
        draft(
          { displayName: "Other", requiresAdditionalPurpose: true },
          { additionalPurpose: "Agency meeting" },
        ),
      ),
    ).toEqual({});
  });
});

describe("cleanPurposeText", () => {
  it("trims the ends of the purpose text and keeps missing text missing", () => {
    const forum = { displayName: "Forum", requiresName: true };
    expect(
      cleanPurposeText(
        draft(forum, {
          eventName: "  Budget forum  ",
          additionalPurpose: null,
        }),
      ),
    ).toEqual(
      draft(forum, { eventName: "Budget forum", additionalPurpose: null }),
    );
  });

  it.each([
    ["replaces a tab with a space", "Budget\tforum", "Budget forum"],
    [
      "replaces a run of hidden characters and its spaces with one space",
      "Budget \t\u200B forum",
      "Budget forum",
    ],
    [
      "replaces C0 and C1 control characters",
      "a\u0000b\u000Bc\u000Cd\u007Fe\u0085f",
      "a b c d e f",
    ],
    [
      "replaces invisible characters",
      "a\u00ADb\u200Cc\u200Dd\u2060e\uFEFFf",
      "a b c d e f",
    ],
    ["keeps runs of ordinary spaces", "Budget  forum", "Budget  forum"],
    [
      "keeps line breaks",
      "Day one\r\nDay two\nDay three",
      "Day one\r\nDay two\nDay three",
    ],
    ["trims the ends after replacing", "\u200B Budget forum\t", "Budget forum"],
    ["empties text of only invisible characters", "\u200B\t\u2060", ""],
  ])("%s in the purpose text", (_, text, sent) => {
    const forum = { displayName: "Forum", requiresName: true };
    expect(
      cleanPurposeText(
        draft(forum, { eventName: text, additionalPurpose: text }),
      ),
    ).toEqual(draft(forum, { eventName: sent, additionalPurpose: sent }));
  });
});
