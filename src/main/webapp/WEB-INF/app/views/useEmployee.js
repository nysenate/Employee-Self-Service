import { useQuery } from "@tanstack/react-query";
import { fetchApiJson } from "app/api/fetchJson";

function getQueryKey(empId, detail) {
  return ["employee", "detail", empId, "full", detail];
}

/**
 * Fetches an employee's details.
 * @param empId The employee id.
 * @param detail Whether to include the detailed fields.
 * @param throwOnError Whether a failure should replace the page with an error. Pass false where
 *                     the details are supporting information the page can stand without, such
 *                     as a supervisor viewing an employee: supervisors do not hold
 *                     EMPLOYEE_INFO for the employees they supervise.
 */
export function useEmployee(empId, detail = true, throwOnError = true) {
  return useQuery({
    queryKey: getQueryKey(empId, detail),
    queryFn: () => {
      return fetchApiJson(`/employees?empId=${empId}&detail=${detail}`).then(
        (body) => body.employee,
      );
    },
    enabled: !!empId,
    staleTime: 60000,
    ...(throwOnError ? {} : { retry: false }),
    throwOnError,
  });
}
