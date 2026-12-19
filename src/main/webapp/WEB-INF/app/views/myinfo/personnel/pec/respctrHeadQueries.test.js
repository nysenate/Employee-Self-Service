import React from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderHook, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { useResponsibilityCenterHeadSearch } from "./respctrHeadQueries";

afterEach(() => vi.unstubAllGlobals());

// Decodes the request URL the way the browser and server do: the browser drops a "#" and
// everything after it, and the server rejects a "%" that does not start a valid escape.
function serverParams(url) {
  const { search } = new URL(url, "http://localhost");
  decodeURIComponent(search);
  return new URLSearchParams(search);
}

describe("useResponsibilityCenterHeadSearch", () => {
  it.each(["sen", "M&O", "S#T", "a+b", "50%"])(
    "sends the term %s to the server as typed",
    async (term) => {
      const fetchMock = vi.fn().mockResolvedValue({
        ok: true,
        json: async () => ({ result: [] }),
      });
      vi.stubGlobal("fetch", fetchMock);
      const queryClient = new QueryClient({
        defaultOptions: { queries: { retry: false } },
      });
      const wrapper = ({ children }) => (
        <QueryClientProvider client={queryClient}>
          {children}
        </QueryClientProvider>
      );

      const { result } = renderHook(
        () => useResponsibilityCenterHeadSearch(term),
        { wrapper },
      );
      await waitFor(() => expect(result.current.isSuccess).toBe(true));

      const params = serverParams(fetchMock.mock.calls[0][0]);
      expect(params.get("term")).toBe(term);
      expect(params.get("limit")).toBe("ALL");
      expect(params.get("offset")).toBe("1");
    },
  );
});
