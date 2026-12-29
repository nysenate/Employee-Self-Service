import React, { useEffect, useRef } from "react";
import { useGooglePlaces } from "../hooks/useGooglePlaces";

const NEW_YORK_STATE_OUTLINE = [
  [40.488737, -74.264832],
  [40.955011, -71.762695],
  [41.294317, -71.932983],
  [40.955011, -73.641357],
  [41.100052, -73.721008],
  [41.215854, -73.487549],
  [41.298444, -73.55072],
  [42.085994, -73.504028],
  [42.747012, -73.267822],
  [43.612217, -73.289795],
  [45.003651, -73.300781],
  [45.011419, -74.959717],
  [43.612217, -77.189941],
  [43.269206, -79.112549],
  [42.843751, -78.936768],
  [42.536892, -79.782715],
  [42.000325, -79.749756],
  [41.983994, -75.366211],
  [41.327326, -74.783936],
  [40.996484, -73.907776],
  [40.653555, -74.058838],
  [40.640009, -74.200287],
];

function component(components, type) {
  return components?.find((item) => item.types.includes(type))?.long_name;
}

export function placeToTravelAddress(place) {
  const parts = place?.address_components;
  if (!parts) return null;
  const streetNumber = component(parts, "street_number");
  const route = component(parts, "route");
  const zip5 = component(parts, "postal_code");
  const address = {
    placeId: place.place_id ?? "",
    name: place.name ?? "",
    addr1: [streetNumber, route].filter(Boolean).join(" "),
    city:
      component(parts, "locality") ??
      component(parts, "administrative_area_level_3") ??
      "",
    state: component(parts, "administrative_area_level_1") ?? "",
    zip5: zip5 ?? "",
    county: (component(parts, "administrative_area_level_2") ?? "").replace(
      / County$/,
      "",
    ),
    country: component(parts, "country") ?? "",
  };
  return {
    ...address,
    formattedAddressWithCounty: travelAddressLabel(address),
  };
}

function travelAddressLabel({ name, addr1, city, state, zip5, county }) {
  let label = name || addr1;
  if (city) label += `, ${city}`;
  if (state) label += `, ${state}`;
  if (zip5) label += ` ${zip5}`;
  if (county) label += ` (${county} County)`;
  return label;
}

export default function AddressAutocomplete({
  id,
  label,
  value,
  error,
  onTextChange,
  onSelect,
  isDisabled = false,
}) {
  const inputRef = useRef(null);
  const onSelectRef = useRef(onSelect);
  const { isReady, isError } = useGooglePlaces();

  useEffect(() => {
    onSelectRef.current = onSelect;
  }, [onSelect]);

  useEffect(() => {
    const Autocomplete = window.google?.maps?.places?.Autocomplete;
    if (!isReady || !Autocomplete || !inputRef.current) return undefined;
    const bounds = new window.google.maps.LatLngBounds();
    NEW_YORK_STATE_OUTLINE.forEach(([lat, lng]) => bounds.extend({ lat, lng }));
    const autocomplete = new Autocomplete(inputRef.current, {
      bounds,
      fields: ["address_components", "formatted_address", "name", "place_id"],
    });
    const listener = autocomplete.addListener("place_changed", () => {
      const address = placeToTravelAddress(autocomplete.getPlace());
      if (address) onSelectRef.current(address);
    });
    return () => listener?.remove?.();
  }, [isReady]);

  return (
    <div>
      <label htmlFor={id} className="mb-1 block font-medium">
        {label}
      </label>
      <input
        ref={inputRef}
        id={id}
        className={`input w-full ${error ? "input--invalid" : ""}`}
        value={value}
        placeholder={`${label} address`}
        autoComplete="off"
        disabled={isDisabled}
        aria-invalid={Boolean(error)}
        aria-describedby={error ? `${id}-error` : undefined}
        onChange={(event) => onTextChange(event.target.value)}
      />
      {isError && (
        <p role="alert" className="mt-1 text-sm font-medium text-red-700">
          Address suggestions could not be loaded. Refresh the page to try
          again.
        </p>
      )}
      {error && (
        <p id={`${id}-error`} className="mt-1 text-sm font-medium text-red-700">
          {error}
        </p>
      )}
    </div>
  );
}
