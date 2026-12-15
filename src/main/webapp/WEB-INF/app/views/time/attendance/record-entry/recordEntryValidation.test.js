import { expect, it } from "vitest";
import { validateRecord } from "app/views/time/attendance/record-entry/recordEntryValidation";

function tempEntry(workHours, empComment = null) {
  return { payType: "TE", date: "2026-12-14", workHours, empComment };
}

it("records which temporary entries have hours and a comment that don't go together", () => {
  const validation = validateRecord(
    {
      timeEntries: [
        tempEntry(4, "9-1"),
        tempEntry(4),
        tempEntry(null, "9-1"),
        tempEntry(0, "called in"),
        tempEntry(null),
      ],
    },
    { availableHours: 100 },
  );

  expect([...validation.incompleteTeEntries]).toEqual([
    [1, "noComment"],
    [2, "noWorkHoursForComment"],
  ]);
  expect(validation.te.noComment).toBe(true);
  expect(validation.te.noWorkHoursForComment).toBe(true);
  expect(validation.invalidFields).toEqual(
    new Set(["1:empComment", "2:empComment"]),
  );
});
