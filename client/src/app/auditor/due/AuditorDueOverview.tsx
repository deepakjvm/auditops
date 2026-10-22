import * as React from "react";
import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import {
  AlertTriangle,
  CalendarCheck,
  Camera,
  CheckCircle2,
  Eye,
  Mail,
} from "lucide-react";
import { format } from "date-fns";
import { useListContext } from "ra-core";
import { cn } from "@/lib/utils";
import { useNavigate, useSearchParams } from "react-router";

import { AuditorDueAggregates } from "./AuditorDueAggregates";
import { getOverdueDays, isCriticalOverdue, isDueToday } from "./dueUtils";
import { DateRangeInput } from "../../assigned/DateRangeInput";
import { AuditDetailsSheet } from "../../audits/AuditDetailsSheet";
import { AuditExecutionModal } from "../AuditExecutionModal";

const filters = [
  <SearchInput
    source="q"
    placeholder="Search store, code, client, city..."
    alwaysOn
  />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput
      placeholder="Filter by city"
      label={false}
      optionText="name"
    />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput
      placeholder="Filter by client"
      label={false}
      optionText="name"
    />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    format={(v: any) => {
      if (v) {
        return {
          from: v.from ? new Date(v.from) : undefined,
          to: v.to ? new Date(v.to) : undefined,
        };
      }
    }}
    parse={(v: any) => {
      if (!v || (!v.from && !v.to)) return undefined;
      return {
        from: v.from ? format(v.from, "yyyy-MM-dd") : undefined,
        to: v.to ? format(v.to, "yyyy-MM-dd") : undefined,
      };
    }}
    alwaysOn
  />,
];

const AuditorDueAlertBanner = () => {
  const { data } = useListContext();
  const criticalCount = React.useMemo(() => {
    return (data || []).filter((item: any) =>
      isCriticalOverdue(
        item.scheduledDate,
        item.store?.shift,
        item.timeFrom,
        item.timeTo,
      ),
    ).length;
  }, [data]);

  if (!criticalCount) return null;

  return (
    <Alert
      variant="destructive"
      className="mb-4 bg-red-50/90 border-red-300 text-red-950 dark:bg-red-950/40 dark:border-red-800 dark:text-red-200"
    >
      <AlertTriangle className="size-4 text-red-600 dark:text-red-400 shrink-0" />
      <AlertTitle className="font-semibold text-red-900 dark:text-red-200">
        Warning: {criticalCount} {criticalCount === 1 ? "Audit" : "Audits"}{" "}
        Scheduled 3+ Days Ago
      </AlertTitle>
      <AlertDescription className="text-red-800/90 dark:text-red-300/90 text-xs sm:text-sm">
        {criticalCount === 1
          ? "There is 1 audit that was scheduled 3 or more days ago and has not been submitted yet. It is highlighted in red below for immediate action."
          : `There are ${criticalCount} audits that were scheduled 3 or more days ago and have not been submitted yet. They are highlighted in red below for immediate action.`}
      </AlertDescription>
    </Alert>
  );
};

export const AuditorDueOverview = () => {
  const navigate = useNavigate();
  const [selectedAuditId, setSelectedAuditId] = React.useState<
    number | string | null
  >(null);
  const [executingAudit, setExecutingAudit] = React.useState<any | null>(null);
  const [searchParams] = useSearchParams();
  const filterParam = searchParams.get("filter");
  const filterDefaultValues = React.useMemo(() => {
    if (!filterParam) return undefined;
    try {
      return JSON.parse(filterParam);
    } catch {
      return undefined;
    }
  }, [filterParam]);

  const todayStr = format(new Date(), "yyyy-MM-dd");

  return (
    <>
      <List
        key={filterParam || "default"}
        resource="auditor/due"
        disableBreadcrumb
        perPage={25}
        sort={{ field: "scheduledDate", order: "ASC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        filterDefaultValues={filterDefaultValues}
        title="Due audits"
      >
        <AuditorDueAggregates />
        <AuditorDueAlertBanner />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            rowClick={(id) => {
              setSelectedAuditId(id);
              return false;
            }}
            rowClassName={(record: any) =>
              isCriticalOverdue(
                record?.scheduledDate,
                record?.store?.shift,
                record?.timeFrom,
                record?.timeTo,
              )
                ? "bg-red-500/[0.08] hover:bg-red-500/[0.14] dark:bg-red-950/40 dark:hover:bg-red-950/60 transition-colors"
                : undefined
            }
            hasBulkActions={false}
          >
            <DataTable.Col
              source="id"
              label="Audit #"
              render={(record: any) => {
                const isCritical = isCriticalOverdue(
                  record?.scheduledDate,
                  record?.store?.shift,
                  record?.timeFrom,
                  record?.timeTo,
                );
                return (
                  <span
                    className={cn(
                      "font-mono",
                      isCritical && "font-bold text-red-700 dark:text-red-400",
                    )}
                  >
                    #{record.id}
                  </span>
                );
              }}
            />

            <DataTable.Col
              label="Status"
              source="status"
              render={(record: any) => {
                const isToday =
                  record.scheduledDate === todayStr ||
                  isDueToday(
                    record?.scheduledDate,
                    record?.status,
                    record?.store?.shift,
                    record?.timeFrom,
                    record?.timeTo,
                  );
                if (isToday) {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-amber-50 text-amber-700 border-amber-300 font-semibold animate-pulse"
                    >
                      Due Today
                    </Badge>
                  );
                }

                const overdueDays = getOverdueDays(
                  record?.scheduledDate,
                  record?.store?.shift,
                  record?.timeFrom,
                  record?.timeTo,
                );
                const isCritical = overdueDays >= 3;

                if (isCritical) {
                  return (
                    <Badge
                      variant="destructive"
                      className="bg-red-600 hover:bg-red-700 text-white font-semibold flex items-center gap-1 shrink-0 shadow-xs"
                    >
                      <AlertTriangle className="size-3 shrink-0" />
                      <span>{overdueDays} Days Overdue</span>
                    </Badge>
                  );
                }

                return (
                  <Badge
                    variant="outline"
                    className="bg-rose-50 text-rose-700 border-rose-300 font-semibold"
                  >
                    Overdue
                  </Badge>
                );
              }}
            />

            <DataTable.Col
              source="scheduledDate"
              label="Scheduled date"
              render={(record: any) => {
                const overdueDays = getOverdueDays(
                  record?.scheduledDate,
                  record?.store?.shift,
                  record?.timeFrom,
                  record?.timeTo,
                );
                if (overdueDays >= 3) {
                  return (
                    <span className="inline-flex items-center gap-1.5 font-semibold text-red-600 dark:text-red-400">
                      <AlertTriangle className="size-3.5 shrink-0 text-red-600 dark:text-red-400" />
                      <span>{record.scheduledDate}</span>
                      <span className="text-[11px] font-normal text-red-500/90 dark:text-red-400/90">
                        ({overdueDays}d ago)
                      </span>
                    </span>
                  );
                }
                return <span>{record.scheduledDate}</span>;
              }}
            />
            <DataTable.Col
              label="Store"
              source="store.name"
              className="font-medium"
            />
            <DataTable.Col label="Store Code" source="store.code" />
            <DataTable.Col label="City" source="store.city.name" />
            <DataTable.Col label="Client" source="store.brand.client.name" />
            <DataTable.Col label="Brand" source="store.brand.name" />

            <DataTable.Col
              label="Project Manager"
              source="projectManager.name"
              render={(record: any) =>
                record.projectManager ? (
                  <span className="flex items-center gap-1.5 text-xs text-muted-foreground">
                    <span>{record.projectManager.name}</span>
                    {record.projectManager.email && (
                      <a
                        href={`mailto:${record.projectManager.email}`}
                        className="text-primary hover:underline inline-flex items-center"
                        onClick={(e) => e.stopPropagation()}
                        title={record.projectManager.email}
                      >
                        <Mail className="size-3" />
                      </a>
                    )}
                  </span>
                ) : (
                  "—"
                )
              }
            />

            <DataTable.Col
              label="Actions"
              source="id"
              render={(record: any) => {
                const hasCheckIn =
                  record.checkInCount !== undefined
                    ? record.checkInCount > 0
                    : !!record.hasCheckInSelfie || !!record.reachedSelfieUrl;
                const hasCheckOut =
                  record.checkOutCount !== undefined
                    ? record.checkOutCount > 0
                    : !!record.hasCheckOutSelfie || !!record.leavingSelfieUrl;
                const hasQcMedia =
                  !!record.hasQcMedia ||
                  (record.qcMediaCount && record.qcMediaCount > 0);
                const canSubmitReport = hasCheckIn && hasCheckOut && hasQcMedia;
                return (
                  <div
                    className="flex items-center gap-1.5 flex-wrap sm:flex-nowrap"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <Button
                      size="sm"
                      variant={hasCheckIn ? "outline" : "default"}
                      className={cn(
                        "h-8 gap-1 text-xs cursor-pointer",
                        hasCheckIn
                          ? "border-emerald-300 text-emerald-700 bg-emerald-50 hover:bg-emerald-100 dark:bg-emerald-950/40 dark:text-emerald-300"
                          : "bg-blue-600 hover:bg-blue-700 text-white",
                      )}
                      onClick={() =>
                        navigate(`/audits/${record.id}/selfies?type=checkin`)
                      }
                      title={
                        hasCheckIn
                          ? "Check-in selfie recorded"
                          : "Upload check-in selfie"
                      }
                    >
                      <Camera className="size-3.5" />
                      <span>Check-in selfie</span>
                      {hasCheckIn && (
                        <CheckCircle2 className="size-3 text-emerald-600 ml-0.5" />
                      )}
                    </Button>

                    <Button
                      size="sm"
                      variant={hasCheckOut ? "outline" : "default"}
                      className={cn(
                        "h-8 gap-1 text-xs cursor-pointer",
                        hasCheckOut
                          ? "border-purple-300 text-purple-700 bg-purple-50 hover:bg-purple-100 dark:bg-purple-950/40 dark:text-purple-300"
                          : "bg-purple-600 hover:bg-purple-700 text-white",
                      )}
                      onClick={() =>
                        navigate(`/audits/${record.id}/selfies?type=checkout`)
                      }
                      title={
                        hasCheckOut
                          ? "Check-out selfie recorded"
                          : "Upload check-out selfie"
                      }
                    >
                      <Camera className="size-3.5" />
                      <span>Check-out selfie</span>
                      {hasCheckOut && (
                        <CheckCircle2 className="size-3 text-purple-600 ml-0.5" />
                      )}
                    </Button>

                    <Button
                      size="sm"
                      variant="default"
                      className={cn(
                        "h-8 gap-1.5 text-white cursor-pointer",
                        canSubmitReport
                          ? "bg-emerald-600 hover:bg-emerald-700"
                          : "bg-emerald-600/70 hover:bg-emerald-600",
                      )}
                      onClick={() => {
                        setExecutingAudit(record);
                      }}
                      title={
                        canSubmitReport
                          ? "Submit final variance report and sign-off copy"
                          : "Complete prerequisites (selfies & QC media) and submit report"
                      }
                    >
                      <CalendarCheck className="size-3.5" />
                      <span>Submit report</span>
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      className="h-8 w-8 p-0"
                      onClick={() => setSelectedAuditId(record.id)}
                      title="View Details"
                    >
                      <Eye className="size-4" />
                    </Button>
                  </div>
                );
              }}
            />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </List>

      <AuditExecutionModal
        audit={executingAudit}
        isOpen={!!executingAudit}
        onClose={() => setExecutingAudit(null)}
        onCompleted={() => {
          setExecutingAudit(null);
          window.location.reload();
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
