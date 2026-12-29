const SPACE_OR_HIDDEN_RUN = /(?:(?![\n\r])[ \p{Cc}\p{Cf}])+/gu;

export function cleanText(text) {
  if (text == null) return text;
  return text
    .replace(SPACE_OR_HIDDEN_RUN, (run) => (/^ +$/.test(run) ? run : " "))
    .trim();
}
