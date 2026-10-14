import { useMemo } from "react";
import { ListBase } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";
import { Building2 } from "lucide-react";
import type { DateRange } from "react-day-picker";
import { format } from "date-fns";

interface AuditsByClientProps {
  dateRange?: DateRange;
  pmId?: number;
}

const AuditsByClient = ({ dateRange, pmId }: AuditsByClientProps) => {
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
          key={filter ? JSON.stringify(filter) : "all"}
          resource="audits/byClient"
          filter={filter}
          disableSyncWithLocation
          storeKey={false}
          perPage={1000}
          sort={{ field: "client", order: "ASC" }}
        >
          <div className="flex items-center gap-2 mb-3">
            <div className="p-1.5 rounded-lg bg-indigo-50 text-indigo-600 dark:bg-indigo-950/60 dark:text-indigo-400">
              <Building2 className="size-5" />
            </div>
            <h2 className="text-xl font-semibold">Audits by Client</h2>
          </div>
          <DataTable hasBulkActions={false} rowClick={false} striped className="max-h-[305px] overflow-y-auto">
            <DataTable.Col source="client" className="font-medium" />
            {!dateRange && <DataTable.Col source="pending" />}
            <DataTable.Col source="scheduled" />
            <DataTable.Col source="assigned" />
            <DataTable.Col source="completed" />
          </DataTable>
        </ListBase>
      </CardContent>
    </Card>
  );
};

export default AuditsByClient;


