import { ListBase } from "ra-core";
import type { RaRecord } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";
import { Calendar } from "lucide-react";
import { Badge } from "@/components/ui/badge";

interface UpcomingAudit extends RaRecord {
  scheduledDate?: string;
  store?: string;
  city?: string;
  client?: string;
  internalEmployees?: string[];
  employees?: string[];
  vendor?: string | null;
}

const isAuditUnassigned = (record?: UpcomingAudit | null) => {
  if (!record) return false;
  const hasEmployees =
    (Array.isArray(record.internalEmployees) && record.internalEmployees.length > 0) ||
    (Array.isArray(record.employees) && record.employees.length > 0);
  const hasVendor = typeof record.vendor === "string" && record.vendor.trim() !== "";
  return !hasEmployees && !hasVendor;
};

const AuditsForNext7Days = () => {
  return (
    <Card>
      <CardContent>
        <ListBase
          resource="audits/next7Days"
          disableSyncWithLocation
          storeKey={false}
          perPage={1000}
          sort={{ field: "scheduledDate", order: "ASC" }}
        >
          <div className="flex items-center gap-2 mb-3">
            <div className="p-1.5 rounded-lg bg-blue-50 text-blue-600 dark:bg-blue-950/60 dark:text-blue-400">
              <Calendar className="size-5" />
            </div>
            <h2 className="text-xl font-semibold">Audits for next 7 days</h2>
          </div>
          <DataTable<UpcomingAudit>
            hasBulkActions={false}
            rowClick={false}
            striped
            className="max-h-[305px] overflow-y-auto"
            rowClassName={(record) =>
              isAuditUnassigned(record)
                ? "bg-amber-50/70 hover:bg-amber-100/70 dark:bg-amber-950/30 dark:hover:bg-amber-950/50 border-l-4 border-l-amber-500 font-medium"
                : "border-l-4 border-l-transparent"
            }
          >
            <DataTable.Col label="Scheduled" source="scheduledDate" />
            <DataTable.Col source="store" className="font-medium" />
            <DataTable.Col source="city" />
            <DataTable.Col source="client" />
            <DataTable.Col
              source="employees"
              label="Employees"
              render={(record: UpcomingAudit) => {
                const emps =
                  record.internalEmployees?.join(", ") ||
                  record.employees?.join(", ");
                if (emps) return emps;
                if (!record.vendor) {
                  return (
                    <Badge
                      variant="outline"
                      className="bg-amber-100/80 text-amber-800 border-amber-300 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-800 text-[11px] font-medium px-1.5 py-0"
                    >
                      Unassigned
                    </Badge>
                  );
                }
                return "-";
              }}
            />
            <DataTable.Col
              source="vendor"
              render={(record: UpcomingAudit) => record.vendor || "-"}
            />
          </DataTable>
        </ListBase>
      </CardContent>
    </Card>
  );
};

export default AuditsForNext7Days;
