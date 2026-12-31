import * as React from "react";
import { useGetList } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router";
import { format, parseISO } from "date-fns";
import {
  AlertTriangle,
  Building2,
  Calendar,
  CalendarCheck,
  Camera,
  Clock,
  Eye,
  Mail,
  MapPin,
  User,
} from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardFooter, CardHeader } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { AuditExecutionModal } from "../AuditExecutionModal";
import { invalidateAuditorQueries } from "../auditorUtils";
import { getOverdueDays, isScheduledToday } from "./runningUtils";

const formatAuditDate = (dateStr?: string | null) => {
  if (!dateStr) return "-";
  try {
    return format(parseISO(dateStr), "dd MMM yyyy");
  } catch {
    return dateStr;
  }
};

interface RunningAuditCardProps {
  audit: any;
  onViewDetails: (id: number | string) => void;
  onExecuteAudit: (audit: any) => void;
  onOpenSelfies: (id: number | string) => void;
}

const RunningAuditCard = ({
  audit,
  onViewDetails,
  onExecuteAudit,
  onOpenSelfies,
}: RunningAuditCardProps) => {
  const storeName =
    audit?.hotel?.oyoName || audit?.hotel?.name || audit?.store?.name || "-";
  const partyCode = audit?.hotel?.code || audit?.store?.code || null;
  const city =
    audit?.hotel?.address?.city?.name || audit?.store?.city?.name || "-";
  const clientName = audit?.hotel
    ? "Oyo"
    : audit?.store?.brand?.client?.name || "-";
  const brandName = audit?.hotel ? null : audit?.store?.brand?.name || null;
  const pm = audit?.projectManager;

  const overdueDays = getOverdueDays(
    audit?.scheduledDate,
    audit?.shift,
    audit?.timeFrom,
    audit?.timeTo
  );
  const scheduledToday = isScheduledToday(audit?.scheduledDate, audit?.status);

  return (
    <Card className="flex flex-col justify-between gap-0 overflow-hidden shadow-2xs hover:border-foreground/25 transition-colors">
      <CardHeader className="p-4 pb-3 space-y-2">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            <h3 className="font-semibold text-base leading-snug text-foreground truncate">
              {storeName}
            </h3>
            <div className="flex flex-wrap items-center gap-2 mt-1 text-xs text-muted-foreground">
              <span className="font-mono">{audit?.id}</span>
              {partyCode && (
                <>
                  <span>·</span>
                  <span className="font-mono">{partyCode}</span>
                </>
              )}
            </div>
          </div>

          {overdueDays > 0 ? (
            <Badge
              variant="outline"
              className={
                overdueDays >= 3
                  ? "shrink-0 border-destructive/40 bg-destructive/10 text-destructive gap-1"
                  : "shrink-0 border-amber-400/60 bg-amber-50 text-amber-800 dark:bg-amber-950/50 dark:text-amber-300 gap-1"
              }
            >
              {overdueDays >= 3 && <AlertTriangle className="size-3" />}
              {overdueDays}d overdue
            </Badge>
          ) : scheduledToday ? (
            <Badge
              variant="outline"
              className="shrink-0 border-emerald-400/60 bg-emerald-50 text-emerald-800 dark:bg-emerald-950/50 dark:text-emerald-300"
            >
              Today
            </Badge>
          ) : null}
        </div>
      </CardHeader>

      <CardContent className="px-4 pb-4 pt-0 space-y-2 text-sm">
        <div className="flex items-center gap-2 text-muted-foreground min-w-0">
          <Building2 className="size-3.5 shrink-0" />
          <span className="truncate text-foreground/90">
            {brandName ? `${clientName} · ${brandName}` : clientName}
          </span>
        </div>

        <div className="flex items-center gap-2 text-muted-foreground min-w-0">
          <MapPin className="size-3.5 shrink-0" />
          <span className="truncate">{city}</span>
        </div>

        <div className="flex items-center gap-2 text-muted-foreground">
          <Calendar className="size-3.5 shrink-0" />
          <span>{formatAuditDate(audit?.scheduledDate)}</span>
        </div>

        <div className="flex items-center gap-2 text-muted-foreground min-w-0">
          <User className="size-3.5 shrink-0" />
          {pm?.name ? (
            <span className="flex items-center gap-1.5 min-w-0">
              <span className="truncate">{pm.name}</span>
              {pm.email && (
                <a
                  href={`mailto:${pm.email}`}
                  className="text-primary hover:underline inline-flex items-center shrink-0"
                  title={pm.email}
                  aria-label={`Email ${pm.name}`}
                >
                  <Mail className="size-3.5" />
                </a>
              )}
            </span>
          ) : (
            <span>—</span>
          )}
        </div>
      </CardContent>

      <CardFooter className="p-3 pt-2.5 border-t bg-muted/20 flex flex-wrap gap-2">
        <Button
          size="sm"
          variant="outline"
          className="flex-1 min-w-[90px] gap-1.5 cursor-pointer"
          onClick={() => onOpenSelfies(audit.id)}
        >
          <Camera className="size-3.5" />
          <span>Selfies</span>
        </Button>
        <Button
          size="sm"
          variant="default"
          className="flex-1 min-w-[120px] gap-1.5 bg-emerald-600 hover:bg-emerald-700 text-white cursor-pointer"
          onClick={() => onExecuteAudit(audit)}
        >
          <CalendarCheck className="size-3.5" />
          <span>Submit report</span>
        </Button>
        <Button
          size="sm"
          variant="outline"
          className="gap-1.5 cursor-pointer text-muted-foreground hover:text-foreground"
          onClick={() => onViewDetails(audit.id)}
        >
          <Eye className="size-3.5" />
          <span>Details</span>
        </Button>
      </CardFooter>
    </Card>
  );
};

export const AuditorRunningOverview = () => {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [selectedAuditId, setSelectedAuditId] = React.useState<
    number | string | null
  >(null);
  const [executingAudit, setExecutingAudit] = React.useState<any | null>(null);

  const { data = [], isPending, refetch } = useGetList<any>("auditor/running", {
    pagination: { page: 1, perPage: 500 },
    sort: { field: "scheduledDate", order: "ASC" },
  });

  return (
    <>
      <div className="space-y-4">
        <h2 className="text-2xl font-bold tracking-tight my-2">
          Running audits
        </h2>

        {isPending ? (
          <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
            {[0, 1, 2].map((i) => (
              <Card key={i} className="p-4 space-y-3">
                <Skeleton className="h-5 w-2/3" />
                <Skeleton className="h-3 w-1/3" />
                <div className="space-y-2 pt-2">
                  <Skeleton className="h-4 w-3/4" />
                  <Skeleton className="h-4 w-1/2" />
                  <Skeleton className="h-4 w-2/3" />
                </div>
                <div className="flex gap-2 pt-2">
                  <Skeleton className="h-8 flex-1" />
                  <Skeleton className="h-8 flex-1" />
                  <Skeleton className="h-8 w-20" />
                </div>
              </Card>
            ))}
          </div>
        ) : data.length === 0 ? (
          <Card className="p-10 text-center border-dashed">
            <div className="flex flex-col items-center justify-center gap-2 text-muted-foreground">
              <Clock className="size-8 opacity-60" />
              <p className="text-sm font-medium text-foreground">
                No running audits
              </p>
              <p className="text-xs">
                Audits scheduled for today or earlier will appear here.
              </p>
            </div>
          </Card>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4 pb-4">
            {data.map((audit) => (
              <RunningAuditCard
                key={audit.id}
                audit={audit}
                onViewDetails={setSelectedAuditId}
                onExecuteAudit={setExecutingAudit}
                onOpenSelfies={(id) => navigate(`/audits/${id}/selfies`)}
              />
            ))}
          </div>
        )}
      </div>

      <AuditExecutionModal
        audit={executingAudit}
        isOpen={!!executingAudit}
        onClose={() => setExecutingAudit(null)}
        onCompleted={async () => {
          const completedId = executingAudit?.id;
          setExecutingAudit(null);
          await invalidateAuditorQueries(queryClient, completedId);
          refetch();
        }}
      />

      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
        canReschedule={false}
      />
    </>
  );
};
