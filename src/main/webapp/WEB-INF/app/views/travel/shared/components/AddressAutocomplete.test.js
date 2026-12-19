import { describe, expect, it } from "vitest";
import { placeToTravelAddress } from "./AddressAutocomplete";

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

describe("placeToTravelAddress", () => {
  it("labels a named place the way the server does", () => {
    expect(placeToTravelAddress(capitol).formattedAddressWithCounty).toBe(
      "New York State Capitol, Albany, NY 12224 (Albany County)",
    );
  });

  it("labels a street address the way the server does", () => {
    expect(placeToTravelAddress(broadway).formattedAddressWithCounty).toBe(
      "250 Broadway, New York, NY 10007 (New York County)",
    );
  });
});
