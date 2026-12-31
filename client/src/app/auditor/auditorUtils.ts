import { QueryClient } from "@tanstack/react-query";

/**
 * Invalidates all queries associated with an auditor's audits, selfies, QC media,
 * and status lists so that UI states immediately reflect changes when navigating.
 */
export const invalidateAuditorQueries = async (
  queryClient: QueryClient,
  auditId?: string | number
) => {
  const auditIdStr = auditId !== undefined ? String(auditId) : undefined;
  await Promise.all([
    auditIdStr
      ? queryClient.invalidateQueries({ queryKey: ["auditSelfies", auditIdStr] })
      : Promise.resolve(),
    auditIdStr
      ? queryClient.invalidateQueries({ queryKey: ["auditQcMedia", auditIdStr] })
      : Promise.resolve(),
    auditIdStr
      ? queryClient.invalidateQueries({ queryKey: ["auditorAudit", auditIdStr] })
      : Promise.resolve(),
    queryClient.invalidateQueries({ queryKey: ["auditor/running"] }),
    queryClient.invalidateQueries({ queryKey: ["auditor/upcoming"] }),
    queryClient.invalidateQueries({ queryKey: ["auditor/in-review"] }),
    queryClient.invalidateQueries({ queryKey: ["auditor/billing"] }),
    queryClient.invalidateQueries({ queryKey: ["auditor/in-review-billing"] }),
    queryClient.invalidateQueries({ queryKey: ["auditor/completed-billing"] }),
    queryClient.invalidateQueries({ queryKey: ["auditor/completed"] }),
    queryClient.invalidateQueries({ queryKey: ["auditorAudits"] }),
    queryClient.invalidateQueries({ queryKey: ["auditorProfile"] }),
    queryClient.invalidateQueries({ queryKey: ["audits"] }),
    queryClient.invalidateQueries({ queryKey: ["auditDetails"] }),
    queryClient.invalidateQueries({ queryKey: ["auditor"] }),
    queryClient.invalidateQueries({
      predicate: (query) => {
        const key = query.queryKey;
        if (!Array.isArray(key) || key.length === 0) return false;
        const first = key[0];
        return (
          typeof first === "string" &&
          (first.startsWith("auditor") || first.startsWith("audit"))
        );
      },
    }),
  ]);
};
