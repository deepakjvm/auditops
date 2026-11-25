import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { usePermissions } from "ra-core";
import {
  AlertTriangle,
  CalendarClock,
  Clock,
  ChevronRight,
  CheckCircle2,
} from "lucide-react";
import { addDays, subDays, format } from "date-fns";

import { Card, CardContent } from "@/components/ui/card";
import { apiUrl, httpClient } from "../dataProvider";

interface NeedsAttentionProps {
  pmId?: number;
  isOyo?: boolean;
}

const NeedsAttention = ({ pmId, isOyo }: NeedsAttentionProps) => {
  const { permissions, isPending: isPermissionsPending } = usePermissions();
  const isAllowed =
    !isPermissionsPending &&
    (permissions === "ROLE_PROJECT_MANAGER" || permissions === "ROLE_BUSINESS_HEAD");

  const queryParams = new URLSearchParams();
  if (pmId) queryParams.set("pmId", String(pmId));
  if (isOyo !== undefined) queryParams.set("isOyo", String(isOyo));
  const pmParam = queryParams.toString() ? `?${queryParams.toString()}` : "";

  const scheduled2Qry = useQuery({
    queryKey: ["scheduledWithin2Days", pmId, isOyo],
    enabled: isAllowed,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/unassigned/within2Days${pmParam}`,
      );
      return json;
    },
  });
  const pending7Qry = useQuery({
    queryKey: ["pendingFor7Days", pmId, isOyo],
    enabled: isAllowed,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/unscheduled/for7Days${pmParam}`,
      );
      return json;
    },
  });

  const scheduledCount = scheduled2Qry.data ?? 0;
  const pendingCount = pending7Qry.data ?? 0;
  const isLoading = scheduled2Qry.isPending || pending7Qry.isPending;
  const hasAlerts = scheduledCount > 0 || pendingCount > 0;

  const now = new Date();
  const scheduledFrom = format(addDays(now, 1), "yyyy-MM-dd");
  const scheduledTo = format(addDays(now, 2), "yyyy-MM-dd");
  const scheduledFilter = encodeURIComponent(
    JSON.stringify({
      scheduledDateRange: {
        from: scheduledFrom,
        to: scheduledTo,
      },
      ...(pmId ? { pmId } : {}),
    })
  );

  const pendingTo = format(subDays(now, 7), "yyyy-MM-dd");
  const pendingFilter = encodeURIComponent(
    JSON.stringify({
      createdDateRange: {
        to: pendingTo,
      },
      ...(pmId ? { pmId } : {}),
    })
  );

  return (
    <Card>
      <CardContent>
        <div className="flex items-center gap-2 mb-3">
          <div className="p-1.5 rounded-lg bg-rose-50 text-rose-600 dark:bg-rose-950/60 dark:text-rose-400">
            <AlertTriangle className="size-5" />
          </div>
          <h2 className="text-xl font-semibold">Needs Attention</h2>
        </div>

        <div className="flex flex-col gap-2.5">
          {!scheduled2Qry.isPending && scheduledCount > 0 && (
            <Link
              to={`/audits?status=unassigned&filter=${scheduledFilter}`}
              className="flex items-center justify-between p-3 rounded-lg border border-amber-200/80 bg-amber-50/60 hover:bg-amber-100/60 dark:border-amber-900/50 dark:bg-amber-950/20 dark:hover:bg-amber-950/40 text-amber-950 dark:text-amber-200 transition-colors group"
            >
              <div className="flex items-center gap-3 min-w-0">
                <div className="p-1.5 rounded-md bg-amber-100 dark:bg-amber-900/50 text-amber-700 dark:text-amber-300 shrink-0">
                  <CalendarClock className="size-4" />
                </div>
                <div className="text-sm font-medium">
                  {scheduledCount}{" "}
                  {scheduledCount === 1 ? "audit" : "audits"} scheduled within the next 2 days without assigned auditors
                </div>
              </div>
              <ChevronRight className="size-4 text-amber-600 group-hover:translate-x-0.5 transition-transform shrink-0" />
            </Link>
          )}

          {!pending7Qry.isPending && pendingCount > 0 && (
            <Link
              to={`/audits?status=pending&filter=${pendingFilter}`}
              className="flex items-center justify-between p-3 rounded-lg border border-rose-200/80 bg-rose-50/60 hover:bg-rose-100/60 dark:border-rose-900/50 dark:bg-rose-950/20 dark:hover:bg-rose-950/40 text-rose-950 dark:text-rose-200 transition-colors group"
            >
              <div className="flex items-center gap-3 min-w-0">
                <div className="p-1.5 rounded-md bg-rose-100 dark:bg-rose-900/50 text-rose-700 dark:text-rose-300 shrink-0">
                  <Clock className="size-4" />
                </div>
                <div className="text-sm font-medium">
                  {pendingCount}{" "}
                  {pendingCount === 1 ? "audit has" : "audits have"} been unscheduled for over a week
                </div>
              </div>
              <ChevronRight className="size-4 text-rose-600 group-hover:translate-x-0.5 transition-transform shrink-0" />
            </Link>
          )}

          {!isLoading && !hasAlerts && (
            <div className="flex items-center gap-2 p-3 text-sm text-muted-foreground border border-dashed rounded-lg">
              <CheckCircle2 className="size-4 text-emerald-500 shrink-0" />
              <span>All audits are on track. No immediate attention needed.</span>
            </div>
          )}
        </div>
      </CardContent>
    </Card>
  );
};

export default NeedsAttention;
