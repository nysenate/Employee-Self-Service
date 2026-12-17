import React from "react";
import {
  ChevronDownIcon,
  ChevronUpDownIcon,
  ChevronUpIcon,
} from "@heroicons/react/16/solid";

/**
 * The server's sort keys for each column of the To-Do Reporting and To-Do Assignment tables,
 * as AngularJS sends them: the column's own key, then a tie-breaker.
 */
export const SORT_KEYS = {
  completed: ["COMPLETED", "NAME"],
  name: ["NAME", "OFFICE"],
  office: ["OFFICE", "NAME"],
};

const directives = (sortKeys, order) =>
  sortKeys.map((key) => `${key}:${order}`);

/** The aria-sort value of the column with these keys, given the sort the page requests. */
function sortDirection(sort, sortKeys) {
  const current = sort.join();
  if (current === directives(sortKeys, "ASC").join()) return "ascending";
  if (current === directives(sortKeys, "DESC").join()) return "descending";
  return "none";
}

// Each click moves a column on: ascending, descending, then the server's default order.
const NEXT_ORDER = { none: "ASC", ascending: "DESC", descending: null };

/** The sort to request after a click on the column with these keys. */
export function nextSort(sort, sortKeys) {
  const order = NEXT_ORDER[sortDirection(sort, sortKeys)];
  return order ? directives(sortKeys, order) : [];
}

const ICONS = {
  ascending: ChevronUpIcon,
  descending: ChevronDownIcon,
  none: ChevronUpDownIcon,
};

export default function SortableHeader({
  sortKeys,
  sort,
  onSort,
  className,
  children,
}) {
  const direction = sortDirection(sort, sortKeys);
  const Icon = ICONS[direction];
  return (
    <th aria-sort={direction} className={className}>
      <button
        type="button"
        onClick={() => onSort(sortKeys)}
        className="inline-flex items-center gap-1 rounded outline-none hover:text-teal-700 focus-visible:ring-2 focus-visible:ring-teal-600"
      >
        {children}
        <Icon
          aria-hidden="true"
          className={`h-4 w-4 shrink-0 ${direction === "none" ? "text-gray-400" : "text-teal-700"}`}
        />
      </button>
    </th>
  );
}
