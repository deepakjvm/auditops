import * as React from "react";
import {
  AutocompleteInput,
  DataTable,
  EditButton,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";

import { useCallback } from "react";
import { matchPath, useLocation, useNavigate, useSearchParams } from "react-router";
import { Clock, UserPlus, X } from "lucide-react";
import { differenceInCalendarDays, format, parseISO } from "date-fns";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Sidebar,
  SidebarContent,
  SidebarHeader,
  SidebarProvider,
} from "@/components/ui/sidebar";
import { Aggregates } from "./Aggregates";
import { AssignAuditors } from "./AssignAuditors";
import { DateRangeInput } from "./DateRangeInput";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import { BulkCancelButton } from "../audits/BulkCancelButton";
import { getScheduledDaysDiff, isTomorrowOrDayAfter } from "./scheduledUtils";
import { Audit } from "../types";

const overviewFilters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    dateRestriction="future"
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
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} />
  </ReferenceInput>,
];

export const Overview = () => {
  const location = useLocation();
  const navigate = useNavigate();
  const [selectedAuditId, setSelectedAuditId] = React.useState<number | string | null>(null);
  const [searchParams] = useSearchParams();
  const filterParam = searchParams.get("filter");
  const filterDefaultValues = React.useMemo(() => {
    if (!filterParam) return undefined;
    try {
      const parsed = JSON.parse(filterParam);
      if (parsed.scheduledDateRange?.from) {
        if (differenceInCalendarDays(parseISO(parsed.scheduledDateRange.from), new Date()) <= 0) {
          delete parsed.scheduledDateRange;
        }
      }
      return Object.keys(parsed).length > 0 ? parsed : undefined;
    } catch {
      return undefined;
    }
  }, [filterParam]);

  const match =
    matchPath("/audits/unassigned/assignAuditors", location.pathname) ||
    matchPath("/audits/unassigned/:id", location.pathname) ||
    matchPath("/audits/scheduled/assignAuditors", location.pathname) ||
    matchPath("/audits/scheduled/:id", location.pathname) ||
    matchPath("audits/scheduled/:id", location.pathname);

  const handleClose = useCallback(() => {
    navigate(`/audits/unassigned?tab=overview`);
  }, [navigate]);

  return (
    <div>
      <List
        key={filterParam || "default"}
        resource="audits/unassigned"
        disableBreadcrumb
        disableSyncWithLocation
        filters={overviewFilters}
        filterDefaultValues={filterDefaultValues}
        pagination={false}
        perPage={25}
        sort={{ field: "store.name", order: "ASC" }}
        title="Unassigned audits"
      >
        <Aggregates />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
              rowClick={(id) => {
                setSelectedAuditId(id);
                return false;
              }}
              rowClassName={(record: Audit) =>
                isTomorrowOrDayAfter(record?.scheduledDate)
                  ? "bg-amber-500/[0.08] hover:bg-amber-500/[0.14] dark:bg-amber-500/[0.10] dark:hover:bg-amber-500/[0.16] transition-colors"
                  : undefined
              }
              bulkActionButtons={
                <div className="flex items-center gap-2">
                  <Button
                    variant="outline"
                    onClick={() => {
                      navigate("/audits/unassigned/assignAuditors?tab=overview");
                    }}
                    className="cursor-pointer"
                  >
                    <UserPlus />
                    {"Assign auditors"}
                  </Button>
                  <BulkCancelButton type="audit" />
                </div>
              }
            >
              <DataTable.Col source="id" />
              <DataTable.Col label="Store" source="store.name" />
              <DataTable.Col label="Client" source="store.brand.client.name" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col
                label="Audit date"
                source="scheduledDate"
                render={(record: Audit) => {
                  const diff = getScheduledDaysDiff(record?.scheduledDate);
                  if (diff === 1 || diff === 2) {
                    return (
                      <div className="flex items-center gap-2">
                        <span className="font-semibold text-amber-900 dark:text-amber-200">
                          {record.scheduledDate}
                        </span>
                        <Badge
                          variant="outline"
                          className="bg-amber-50 text-amber-800 border-amber-300 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800 text-[11px] font-medium gap-1 shrink-0"
                        >
                          <Clock className="size-3 text-amber-600 dark:text-amber-400" />
                          <span>{diff === 1 ? "Tomorrow" : "Day after tomorrow"}</span>
                        </Badge>
                      </div>
                    );
                  }
                  return <span>{record?.scheduledDate}</span>;
                }}
              />
              <DataTable.Col
                label="Actions"
                className="text-right"
                render={(record) => (
                  <div
                    className="flex items-center justify-end gap-1"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <EditButton record={record} />
                  </div>
                )}
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
        </div>
      </List>

      <SidebarProvider
        open={!!match}
        style={{
          // @ts-ignore
          "--sidebar-width": "25rem",
          "--sidebar-width-mobile": "20rem",
        }}
        className="min-h-0 h-auto"
      >
        <Sidebar collapsible="offcanvas" variant="sidebar" side="right">
          {!!match && (
            <>
              <SidebarHeader>
                <h3 className="flex justify-between items-center text-lg font-semibold mb-1 ml-1">
                  {"Assign auditors"}
                  <Button
                    variant="ghost"
                    size="icon"
                    onClick={handleClose}
                    className="cursor-pointer"
                  >
                    <X className="h-4 w-4" />
                  </Button>
                </h3>
              </SidebarHeader>
              <SidebarContent className="px-4 pt-1 pb-4">
                <AssignAuditors
                  redirectLocation="overview"
                  onCancel={handleClose}
                />
              </SidebarContent>
            </>
          )}
        </Sidebar>
      </SidebarProvider>
      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
      />
    </div>
  );
};
