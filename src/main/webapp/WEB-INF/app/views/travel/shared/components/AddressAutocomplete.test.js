import React from "react";
import { render } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import AddressAutocomplete, {
  placeToTravelAddress,
} from "./AddressAutocomplete";

vi.mock("app/hooks/useConfig", () => ({
  useConfig: () => ({ data: {}, isSuccess: true }),
}));

const capitol = {
  place_id: "ChIJKwvcpToK3okRECXf-FfVrnI",
  name: "New York State Capitol",
  formatted_address: "State St. and, Washington Ave, Albany, NY 12224, USA",
  address_components: [
    { long_name: "State St. and", short_name: "", types: [] },
    {
      long_name: "Washington Avenue",
      short_name: "Washington Ave",
      types: ["route"],
    },
    {
      long_name: "Downtown",
      short_name: "Downtown",
      types: ["neighborhood", "political"],
    },
    {
      long_name: "Albany",
      short_name: "Albany",
      types: ["locality", "political"],
    },
    {
      long_name: "Albany County",
      short_name: "Albany County",
      types: ["administrative_area_level_2", "political"],
    },
    {
      long_name: "New York",
      short_name: "NY",
      types: ["administrative_area_level_1", "political"],
    },
    {
      long_name: "United States",
      short_name: "US",
      types: ["country", "political"],
    },
    { long_name: "12224", short_name: "12224", types: ["postal_code"] },
  ],
};

const broadway = {
  place_id: "ChIJC9M7vhhawokRnkjz1N-FJdY",
  name: "250 Broadway",
  formatted_address: "250 Broadway, New York, NY 10007, USA",
  address_components: [
    { long_name: "250", short_name: "250", types: ["street_number"] },
    { long_name: "Broadway", short_name: "Broadway", types: ["route"] },
    {
      long_name: "Manhattan",
      short_name: "Manhattan",
      types: ["political", "sublocality", "sublocality_level_1"],
    },
    {
      long_name: "New York",
      short_name: "New York",
      types: ["locality", "political"],
    },
    {
      long_name: "New York County",
      short_name: "New York County",
      types: ["administrative_area_level_2", "political"],
    },
    {
      long_name: "New York",
      short_name: "NY",
      types: ["administrative_area_level_1", "political"],
    },
    {
      long_name: "United States",
      short_name: "US",
      types: ["country", "political"],
    },
    { long_name: "10007", short_name: "10007", types: ["postal_code"] },
    { long_name: "2516", short_name: "2516", types: ["postal_code_suffix"] },
  ],
};

const brooklyn = {
  place_id: "ChIJB150eVVawokRUjqR0tshotg",
  name: "497 Carroll St",
  formatted_address: "497 Carroll St, Brooklyn, NY 11215, USA",
  address_components: [
    { long_name: "497", short_name: "497", types: ["street_number"] },
    {
      long_name: "Carroll Street",
      short_name: "Carroll St",
      types: ["route"],
    },
    {
      long_name: "Brooklyn",
      short_name: "Brooklyn",
      types: ["political", "sublocality", "sublocality_level_1"],
    },
    {
      long_name: "Kings County",
      short_name: "Kings County",
      types: ["administrative_area_level_2", "political"],
    },
    {
      long_name: "New York",
      short_name: "NY",
      types: ["administrative_area_level_1", "political"],
    },
    {
      long_name: "United States",
      short_name: "US",
      types: ["country", "political"],
    },
    { long_name: "11215", short_name: "11215", types: ["postal_code"] },
  ],
};

describe("placeToTravelAddress", () => {
  it("saves the full state name", () => {
    expect(placeToTravelAddress(capitol).state).toBe("New York");
  });

  it.each([
    ["nothing else", null, ""],
    [
      "a town",
      {
        long_name: "Colonie",
        short_name: "Colonie",
        types: ["administrative_area_level_3", "political"],
      },
      "Colonie",
    ],
    [
      "a postal town",
      { long_name: "Brooklyn", short_name: "Brooklyn", types: ["postal_town"] },
      "",
    ],
  ])("picks the city of a place with no locality and %s", (_, part, city) => {
    const place = {
      ...brooklyn,
      address_components: [...brooklyn.address_components, part].filter(
        Boolean,
      ),
    };
    expect(placeToTravelAddress(place).city).toBe(city);
  });

  it("labels a named place the way the server does", () => {
    expect(placeToTravelAddress(capitol).formattedAddressWithCounty).toBe(
      "New York State Capitol, Albany, New York 12224 (Albany County)",
    );
  });

  it("labels a street address the way the server does", () => {
    expect(placeToTravelAddress(broadway).formattedAddressWithCounty).toBe(
      "250 Broadway, New York, New York 10007 (New York County)",
    );
  });
});

class FakeLatLngBounds {
  south = 90;
  west = 180;
  north = -90;
  east = -180;

  extend({ lat, lng }) {
    this.south = Math.min(this.south, lat);
    this.west = Math.min(this.west, lng);
    this.north = Math.max(this.north, lat);
    this.east = Math.max(this.east, lng);
    return this;
  }

  contains({ lat, lng }) {
    return (
      lat >= this.south &&
      lat <= this.north &&
      lng >= this.west &&
      lng <= this.east
    );
  }
}

describe("AddressAutocomplete", () => {
  afterEach(() => {
    delete window.google;
  });

  it("biases suggestions to New York State without limiting them to it", () => {
    const Autocomplete = vi.fn(() => ({ addListener: vi.fn() }));
    window.google = {
      maps: { LatLngBounds: FakeLatLngBounds, places: { Autocomplete } },
    };
    render(
      <AddressAutocomplete
        id="to"
        label="Destination"
        value=""
        onTextChange={() => {}}
        onSelect={() => {}}
      />,
    );

    const { bounds, strictBounds } = Autocomplete.mock.calls[0][1];
    const places = {
      "250 Broadway": { lat: 40.7128, lng: -74.0086 },
      Buffalo: { lat: 42.8864, lng: -78.8784 },
      Plattsburgh: { lat: 44.6995, lng: -73.4529 },
      Montauk: { lat: 41.0359, lng: -71.9545 },
      Boston: { lat: 42.3601, lng: -71.0589 },
      Philadelphia: { lat: 39.9526, lng: -75.1652 },
    };
    expect(
      Object.keys(places).filter((name) => bounds?.contains(places[name])),
    ).toEqual(["250 Broadway", "Buffalo", "Plattsburgh", "Montauk"]);
    expect(strictBounds).toBeFalsy();
  });
});
