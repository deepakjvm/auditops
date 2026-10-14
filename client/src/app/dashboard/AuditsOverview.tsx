import { useMemo, useState } from "react";
import { FilterContext, ListBase, useListContext } from "ra-core";
import type { RaRecord } from "ra-core";
import {
  AutocompleteInput,
  DataTable,
  FilterButton,
  FilterForm,
  ReferenceInput,
  SearchInput,
  SelectInput,
} from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";
import { Calendar } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import type { DateRange } from "react-day-picker";
import { format } from "date-fns";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";

interface UpcomingAudit extends RaRecord {
  scheduledDate?: string;
  store?: string;
  city?: string;
  client?: string;
  internalEmployees?: string[];
  employees?: string[];
  vendor?: string | null;
  status?: string;
}

interface AuditsOverviewProps {
  dateRange?: DateRange;
  pmId?: number;
}

const isAuditUnassigned = (record?: UpcomingAudit | null) => {
  if (!record) return false;
  if (record.status === "scheduled") return true;
  if (record.status === "completed") return false;
  const hasEmployees =
    (Array.isArray(record.internalEmployees) && record.internalEmployees.length > 0) ||
    (Array.isArray(record.employees) && record.employees.length > 0);
  const hasVendor = typeof record.vendor === "string" && record.vendor.trim() !== "";
  return !hasEmployees && !hasVendor;
};

const statusChoices = [
  { id: "scheduled", name: "Unassigned" },
  { id: "assigned", name: "Assigned" },
  { id: "completed", name: "Completed" },
];

const upcomingFilters = [
  <SearchInput source="q" placeholder="Search party or client" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by client" label={false} optionText="name" />
  </ReferenceInput>,
  <SelectInput
    source="status"
    emptyText="All statuses"
    choices={statusChoices}
    alwaysOn
    label={false}
  />,
  <ReferenceInput source="employeeId" reference="internal-auditors">
    <AutocompleteInput placeholder="Filter by auditor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="vendorId" reference="vendors">
    <AutocompleteInput placeholder="Filter by vendor" label={false} optionText="name" />
  </ReferenceInput>,
];

const AuditsHeader = ({ dateRange }: { dateRange?: DateRange }) => {
  const { total, isPending } = useListContext();

  return (
    <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
      <div className="flex items-center gap-2">
        <div className="p-1.5 rounded-lg bg-blue-50 text-blue-600 dark:bg-blue-950/60 dark:text-blue-400">
          <Calendar className="size-5" />
        </div>
        <h2 className="text-xl font-semibold">
          {dateRange?.from ? "Audits" : "Upcoming Audits"}
        </h2>
        {!isPending && total !== undefined && (
          <Badge variant="outline" className="text-xs font-medium">
            {total}
          </Badge>
        )}
      </div>
      <div className="flex items-center gap-2">
        {dateRange?.from && (
          <Badge variant="secondary" className="text-xs font-normal">
            {format(dateRange.from, "MMM d, yyyy")}
            {dateRange.to &&
            format(dateRange.from, "yyyy-MM-dd") !== format(dateRange.to, "yyyy-MM-dd")
              ? ` - ${format(dateRange.to, "MMM d, yyyy")}`
              : ""}
          </Badge>
        )}
        <FilterButton />
      </div>
    </div>
  );
};

export const AuditsOverview = ({ dateRange, pmId }: AuditsOverviewProps) => {
  const [selectedAuditId, setSelectedAuditId] = useState<number | null>(null);

  const filter = useMemo(() => {
    const filterObj: Record<string, any> = {};
    if (dateRange?.from) {
      filterObj.dateRange = {
        from: format(dateRange.from, "yyyy-MM-dd"),
        to: format(dateRange.to ?? dateRange.from, "yyyy-MM-dd"),
      };
    }
    if (pmId) {
      filterObj.pmId = pmId;
    }
    return Object.keys(filterObj).length > 0 ? filterObj : undefined;
  }, [dateRange, pmId]);

  return (
    <Card>
      <CardContent>
        <ListBase
          key={filter ? JSON.stringify(filter) : "upcoming"}
          resource="audits/upcoming"
          filter={filter}
          disableSyncWithLocation
          storeKey={false}
          perPage={1000}
          sort={{ field: "scheduledDate", order: "ASC" }}
        >
          <FilterContext.Provider value={upcomingFilters}>
            <AuditsHeader dateRange={dateRange} />
            <div className="mb-3">
              <FilterForm />
            </div>
          <DataTable<UpcomingAudit>
            hasBulkActions={false}
            rowClick={(id) => {
              setSelectedAuditId(Number(id));
              return false;
            }}
            striped
            className="max-h-[360px] overflow-y-auto"
            rowClassName={(record) => {
              if (record?.status === "completed") {
                return "hover:bg-emerald-50/50 dark:hover:bg-emerald-950/20 border-l-4 border-l-emerald-500 cursor-pointer";
              }
              if (isAuditUnassigned(record)) {
                return "bg-amber-50/70 hover:bg-amber-100/70 dark:bg-amber-950/30 dark:hover:bg-amber-950/50 border-l-4 border-l-amber-500 font-medium cursor-pointer";
              }
              return "hover:bg-muted/50 border-l-4 border-l-indigo-400 cursor-pointer";
            }}
          >
            <DataTable.Col
              label="Scheduled"
              source="scheduledDate"
              render={(record: UpcomingAudit) => {
                if (!record.scheduledDate) return "-";
                try {
                  return format(new Date(record.scheduledDate), "MMM dd, yyyy");
                } catch {
                  return record.scheduledDate;
                }
              }}
            />
            <DataTable.Col source="store" label="Party name" className="font-medium" />
            <DataTable.Col source="city" />
            <DataTable.Col source="client" />
            <DataTable.Col
              source="employees"
              label="Auditor"
              render={(record: UpcomingAudit) => {
                const emps =
                  record.internalEmployees?.join(", ") ||
                  record.employees?.join(", ");
                if (emps) return emps;
                if (record.status === "completed") return "Completed";
                if (!record.vendor) {
                  return (
                    <span className="text-xs text-muted-foreground italic">
                      None assigned
                    </span>
                  );
                }
                return "-";
              }}
            />
            <DataTable.Col
              source="vendor"
              render={(record: UpcomingAudit) => record.vendor || "-"}
            />
            <DataTable.Col
              source="status"
              label="Status"
              render={(record: UpcomingAudit) => {
                if (record.status === "completed") {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-emerald-100/80 text-emerald-800 border-emerald-300 dark:bg-emerald-950/60 dark:text-emerald-300 dark:border-emerald-800 text-[11px] font-medium px-1.5 py-0"
                    >
                      Completed
                    </Badge>
                  );
                }
                if (
                  record.status === "assigned" ||
                  (!isAuditUnassigned(record) && record.status !== "scheduled")
                ) {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-indigo-100/80 text-indigo-800 border-indigo-300 dark:bg-indigo-950/60 dark:text-indigo-300 dark:border-indigo-800 text-[11px] font-medium px-1.5 py-0"
                    >
                      Assigned
                    </Badge>
                  );
                }
                return (
                  <Badge
                    variant="outline"
                    className="bg-amber-100/80 text-amber-800 border-amber-300 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-800 text-[11px] font-medium px-1.5 py-0"
                  >
                    Unassigned
                  </Badge>
                );
              }}
            />
          </DataTable>
          </FilterContext.Provider>
        </ListBase>
      </CardContent>
      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
      />
    </Card>
  );
};

export default AuditsOverview;
