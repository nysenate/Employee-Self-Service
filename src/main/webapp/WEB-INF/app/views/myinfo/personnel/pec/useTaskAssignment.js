import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { buildQueryString } from "app/utils/apiUtils";
import { fetchApiJson } from "app/api/fetchJson";

const taskAssignmentKeys = {
  all: ["tasks", "assignments"],
  list: (empId) => [...taskAssignmentKeys.all, empId, "list"],
  search: (params) => [...taskAssignmentKeys.all, "search", params],
  detail: (empId, taskId) => [...taskAssignmentKeys.all, empId, taskId],
  potential: (params) => [...taskAssignmentKeys.all, "potential", params],
};

/**
 * @param throwOnError Whether a failure with no list loaded replaces the page with an error.
 *                     Pass false outside the page's error boundary, as the menu badge does.
 */
export function useTaskAssignments(empId, { throwOnError = true } = {}) {
  return useQuery({
    queryKey: taskAssignmentKeys.list(empId),
    queryFn: () => {
      return fetchApiJson(
        `/personnel/task/assignment/${empId}?detail=true&activeOnly=true`,
      ).then((body) => body.assignments);
    },
    enabled: !!empId,
    throwOnError: (_error, query) =>
      throwOnError && query.state.data === undefined,
  });
}

/** The data is null when the task is not assigned to the employee (a 404). */
export function useTaskAssignment(empId, taskId) {
  return useQuery({
    queryKey: taskAssignmentKeys.detail(empId, taskId),
    queryFn: () => {
      return fetchApiJson(`/personnel/task/assignment/${empId}/${taskId}`).then(
        (body) => body.task,
        (error) => {
          if (error.response?.status === 404) return null;
          throw error;
        },
      );
    },
    enabled: !!empId && Number.isFinite(taskId),
    throwOnError: (_error, query) => query.state.data === undefined,
  });
}

export function useAcknowledgeDocument() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ empId, taskId }) =>
      fetchApiJson(
        `/personnel/task/acknowledgment?empId=${empId}&taskId=${taskId}`,
        { method: "POST" },
      ),
    onSuccess: (data, { empId, taskId }) => {
      return queryClient.invalidateQueries({
        queryKey: taskAssignmentKeys.all,
      });
    },
  });
}

export function useSubmitVideoCodes() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data) =>
      fetchApiJson(`/personnel/task/video/code`, {
        method: "POST",
        payload: data,
      }),
    onSuccess: (data, { empId, taskId }) => {
      return queryClient.invalidateQueries({
        queryKey: taskAssignmentKeys.all,
      });
    },
  });
}

export function useSubmitEthicsLiveForm() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data) =>
      fetchApiJson(`/personnel/task/ethics/live/code`, {
        method: "POST",
        payload: data,
      }),
    onSuccess: (data, { empId, taskId }) => {
      return queryClient.invalidateQueries({
        queryKey: taskAssignmentKeys.all,
      });
    },
  });
}

export function useManuallyOverrideCompletionStatus() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data) =>
      fetchApiJson(
        `/admin/personnel/task/override/completion/${data.assignedEmpId}/${data.taskId}/${data.isCompleted}`,
        { method: "POST" },
      ),
    onSuccess: (data) => {
      return queryClient.invalidateQueries({
        queryKey: taskAssignmentKeys.all,
      });
    },
  });
}

export function useManuallyDeactivateTaskAssignment() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data) =>
      fetchApiJson(
        `/admin/personnel/task/override/activation/${data.assignedEmpId}/${data.taskId}/${data.isActive}`,
        { method: "POST" },
      ),
    onSuccess: (data) => {
      return queryClient.invalidateQueries({
        queryKey: taskAssignmentKeys.all,
      });
    },
  });
}

export function useManuallyAssignTask() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data) =>
      fetchApiJson(
        `/admin/personnel/task/override/assign/${data.assignedEmpId}/${data.taskId}`,
        { method: "POST" },
      ),
    onSuccess: (data) => {
      return queryClient.invalidateQueries({
        queryKey: taskAssignmentKeys.all,
      });
    },
  });
}

export function useSearchTaskAssignments(state) {
  const queryParams = searchTaskAssignmentsQueryParams(state);
  return useQuery({
    queryKey: taskAssignmentKeys.search(queryParams),
    queryFn: ({ signal }) => {
      return fetchApiJson(`/personnel/task/assignments?${queryParams}`, {
        signal,
      }).then((data) => ({ ...data, filters: state }));
    },
    placeholderData: keepPreviousData,
  });
}

export function useSearchPotentialAssignments(state) {
  const queryParams = searchTaskAssignmentsQueryParams(state);
  return useQuery({
    queryKey: taskAssignmentKeys.potential(queryParams),
    queryFn: ({ signal }) => {
      return fetchApiJson(`/personnel/task/emp/assignSearch?${queryParams}`, {
        signal,
      }).then((data) => ({ ...data, filters: state }));
    },
    placeholderData: keepPreviousData,
  });
}

// Converts the state object into string of query parameters for the search task assignments endpoints.
export function searchTaskAssignmentsQueryParams(state) {
  const searchParams = {
    ...state,
    respCtrHead: state.respCtrHead.map((r) => r.code),
  };
  return buildQueryString(searchParams);
}

/**
 * Explains why a manual assignment override failed, for display in its dialog.
 */
export function overrideErrorMessage(error) {
  switch (error?.response?.status) {
    case 401:
    case 403:
      return "You do not have permission to change task assignments.";
    case 404:
      return "This assignment no longer exists. Refresh the page to see its current status.";
    default:
      return "Please try again.";
  }
}
