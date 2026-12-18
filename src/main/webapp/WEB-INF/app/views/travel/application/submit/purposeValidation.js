export function validatePurpose(draft) {
  const purpose = draft.amendment?.purposeOfTravel;
  const eventType = purpose?.eventType;
  const errors = {};

  if (!eventType) {
    errors.eventType = "A purpose of travel is required.";
  }
  if (eventType?.requiresName && !purpose?.eventName?.trim()) {
    errors.eventName = `The ${eventType.displayName.toLowerCase()} name is required.`;
  }
  if (
    eventType?.requiresAdditionalPurpose &&
    !purpose?.additionalPurpose?.trim()
  ) {
    errors.additionalPurpose =
      "A description of your purpose of travel is required.";
  }

  return errors;
}

const SPACE_OR_HIDDEN_RUN = /(?:(?![\n\r])[ \p{Cc}\p{Cf}])+/gu;

function cleanText(text) {
  if (text == null) return text;
  return text
    .replace(SPACE_OR_HIDDEN_RUN, (run) => (/^ +$/.test(run) ? run : " "))
    .trim();
}

export function cleanPurposeText(draft) {
  const purpose = draft.amendment?.purposeOfTravel;
  if (!purpose) return draft;
  return {
    ...draft,
    amendment: {
      ...draft.amendment,
      purposeOfTravel: {
        ...purpose,
        eventName: cleanText(purpose.eventName),
        additionalPurpose: cleanText(purpose.additionalPurpose),
      },
    },
  };
}
