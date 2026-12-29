import React from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderHook, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { useGooglePlaces } from "./useGooglePlaces";

describe("Google Places loader", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.resetModules();
    delete window.google;
    document.head
      .querySelectorAll('script[src*="maps.google.com/maps/api/js"]')
      .forEach((script) => script.remove());
  });

  afterEach(() => {
    vi.useRealTimers();
    delete window.google;
  });

  it("resolves when the Google Places API initializes", async () => {
    const { loadGooglePlaces } = await import("./useGooglePlaces");
    const loading = loadGooglePlaces("test-key");
    const script = document.head.querySelector(
      'script[src*="maps.google.com/maps/api/js"]',
    );
    window.google = { maps: { places: { Autocomplete: vi.fn() } } };
    script.dispatchEvent(new Event("load"));

    await expect(loading).resolves.toBeUndefined();
  });

  it("rejects instead of hanging when an existing script never initializes Places", async () => {
    const script = document.createElement("script");
    script.src = "https://maps.google.com/maps/api/js?libraries=places";
    document.head.appendChild(script);
    const { loadGooglePlaces } = await import("./useGooglePlaces");

    const loading = loadGooglePlaces("test-key");
    const rejection = expect(loading).rejects.toThrow("timed out");
    await vi.advanceTimersByTimeAsync(10000);
    await rejection;
  });
});

describe("useGooglePlaces", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("reports an error when the config holding the Maps key fails to load", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue({
        ok: false,
        status: 500,
        statusText: "Internal Server Error",
        json: async () => ({}),
      }),
    );
    const queryClient = new QueryClient();
    const wrapper = ({ children }) => (
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    );

    const { result } = renderHook(() => useGooglePlaces(), { wrapper });

    await waitFor(() =>
      expect(result.current).toEqual({ isReady: false, isError: true }),
    );
  });
});
