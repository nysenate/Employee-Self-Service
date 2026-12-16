import { describe, expect, it } from "vitest";
import { buildQueryString } from "app/utils/apiUtils";

// Decodes the query string the way the server does once it is in a request URL.
// Like the server, it rejects a "%" that does not start a valid escape.
function serverParams(queryString) {
  const { search } = new URL(`http://localhost/api/v1/search?${queryString}`);
  decodeURIComponent(search);
  return new URLSearchParams(search);
}

describe("buildQueryString", () => {
  it.each(["smi&th", "smith+a", "smi%th", "smi#th"])(
    "sends the value %s to the server as typed, followed by the other parameters",
    (name) => {
      const params = serverParams(
        buildQueryString({
          name,
          empActive: true,
          sort: ["NAME:ASC", "OFFICE:ASC"],
        }),
      );

      expect(params.getAll("name")).toEqual([name]);
      expect(params.get("empActive")).toBe("true");
      expect(params.getAll("sort")).toEqual(["NAME:ASC", "OFFICE:ASC"]);
    },
  );
});
