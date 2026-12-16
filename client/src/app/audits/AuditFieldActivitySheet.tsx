import * as React from "react";
import { useQuery } from "@tanstack/react-query";
import { usePermissions } from "ra-core";
import {
  Activity,
  AlertTriangle,
  CheckCircle2,
  Clock,
  UserCheck,
  XCircle,
} from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet";
import { Skeleton } from "@/components/ui/skeleton";
import {
  getAuditCity,
  getAuditLocationCode,
  getAuditLocationName,
} from "@/lib/auditLocation";
import { apiUrl, httpClient } from "../dataProvider";
import { AuditDetailResponse } from "../types";
import { AuditFieldActivityTab } from "./AuditFieldActivityTab";

interface AuditFieldActivitySheetProps {
  auditId: number | string | null;
  open: boolean;
  onClose: () => void;
  onSuccess?: () => void;
}

const renderStatusBadge = (status?: string) => {
  const s = (status || "").toLowerCase();
  switch (s) {
    case "missed":
      return (
        <Badge
          variant="outline"
          className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 gap-1.5 font-medium"
        >
          <AlertTriangle className="h-3.5 w-3.5" />
          Missed Schedule
        </Badge>
      );
    case "pending":
      return (
        <Badge
          variant="outline"
          className="bg-indigo-50 text-indigo-700 border-indigo-300 dark:bg-indigo-950/40 dark:text-indigo-400 gap-1.5 font-medium"
        >
          <UserCheck className="h-3.5 w-3.5" />
          Pending
        </Badge>
      );
    case "in_review":
    case "in-review":
    case "inreview":
      return (
        <Badge
          variant="outline"
          className="bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-400 gap-1.5 font-medium"
        >
          <Clock className="h-3.5 w-3.5" />
          In Review
        </Badge>
      );
    case "running":
      return (
        <Badge
          variant="outline"
          className="bg-blue-100/80 text-blue-800 border-blue-300 dark:bg-blue-950/60 dark:text-blue-300 dark:border-blue-800 gap-1.5 font-medium"
        >
          <span className="w-2 h-2 rounded-full bg-blue-600 animate-pulse" />
          Running
        </Badge>
      );
    case "completed":
      return (
        <Badge
          variant="outline"
          className="bg-emerald-50 text-emerald-700 border-emerald-300 dark:bg-emerald-950/40 dark:text-emerald-400 gap-1.5 font-medium"
        >
          <CheckCircle2 className="h-3.5 w-3.5" />
          Completed
        </Badge>
      );
    case "cancelled":
      return (
        <Badge
          variant="outline"
          className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 gap-1.5 font-medium"
        >
          <XCircle className="h-3.5 w-3.5" />
          Cancelled
        </Badge>
      );
    default:
      return (
        <Badge variant="secondary" className="capitalize">
          {status || "Unknown"}
        </Badge>
      );
  }
};

export const AuditFieldActivitySheet: React.FC<AuditFieldActivitySheetProps> = ({
  auditId,
  open,
  onClose,
  onSuccess,
}) => {
  const { permissions } = usePermissions();
  const isAuditor = permissions === "ROLE_AUDITOR";
  const isBusinessHead =
    permissions === "ROLE_BUSINESS_HEAD" ||
    (typeof permissions === "string" &&
      permissions.includes("ROLE_BUSINESS_HEAD"));
  const canManage =
    !isAuditor && !isBusinessHead && permissions === "ROLE_PROJECT_MANAGER";

  const {
    data: audit,
    isLoading,
    isError,
    refetch,
  } = useQuery<AuditDetailResponse | null>({
    queryKey: ["auditDetails", auditId],
    queryFn: async () => {
      if (!auditId) return null;
      const response = await httpClient(`${apiUrl}/audits/${auditId}`);
      return response.json;
    },
    enabled: !!auditId && open,
  });

  const city = audit ? getAuditCity(audit) : null;

  return (
    <Sheet open={open} onOpenChange={(isOpen) => !isOpen && onClose()}>
      <SheetContent
        side="right"
        className="sm:max-w-xl md:max-w-2xl w-full flex flex-col p-0 overflow-hidden"
      >
        <SheetHeader className="p-6 pb-4 border-b bg-muted/20">
          <div className="flex items-center justify-between gap-2 pr-6">
            <span className="text-xs font-semibold tracking-wider text-muted-foreground uppercase flex items-center gap-1.5">
              <Activity className="h-3.5 w-3.5 text-primary" />
              <span>Audit #{auditId} • Field Activity</span>
            </span>
            {renderStatusBadge(audit?.status)}
          </div>
          <SheetTitle className="text-xl font-bold mt-1 text-left line-clamp-1">
            {isLoading ? (
              <Skeleton className="h-6 w-48" />
            ) : (
              getAuditLocationName(audit) || "Field Activity"
            )}
          </SheetTitle>
          <SheetDescription className="text-left text-xs text-muted-foreground flex items-center gap-1.5 mt-0.5">
            {isLoading ? (
              <Skeleton className="h-4 w-64" />
            ) : (
              <>
                <span>
                  Party Code: {getAuditLocationCode(audit) || "-"}
                </span>
                <span>•</span>
                <span>
                  {city?.name || "-"} ({city?.zone || "-"} Zone)
                </span>
              </>
            )}
          </SheetDescription>
        </SheetHeader>

        <div className="flex-1 overflow-y-auto p-6 space-y-4">
          {isLoading ? (
            <div className="space-y-4">
              <Skeleton className="h-24 w-full" />
              <Skeleton className="h-32 w-full" />
              <Skeleton className="h-28 w-full" />
            </div>
          ) : isError || !audit ? (
            <div className="text-center py-12 text-muted-foreground">
              <p>Failed to load field activity details.</p>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={onClose}
                className="mt-4"
              >
                Close
              </Button>
            </div>
          ) : (
            <AuditFieldActivityTab
              audit={audit}
              canManage={canManage}
              onRefresh={() => {
                refetch();
                onSuccess?.();
              }}
            />
          )}
        </div>

        <SheetFooter className="p-4 border-t bg-muted/10 flex flex-row items-center justify-end gap-2">
          <Button
            type="button"
            variant="outline"
            onClick={onClose}
            className="cursor-pointer"
          >
            Close
          </Button>
        </SheetFooter>
      </SheetContent>
    </Sheet>
  );
};
