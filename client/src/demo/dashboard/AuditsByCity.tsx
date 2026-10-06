import { useMemo } from "react";
import { ListBase } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";
import { MapPin } from "lucide-react";
import type { DateRange } from "react-day-picker";
import { format } from "date-fns";

interface AuditsByCityProps {
  dateRange?: DateRange;
}

const AuditsByCity = ({ dateRange }: AuditsByCityProps) => {
  const filter = useMemo(() => {
    if (!dateRange?.from) return undefined;
    return {
      dateRange: {
        from: format(dateRange.from, "yyyy-MM-dd"),
        to: format(dateRange.to ?? dateRange.from, "yyyy-MM-dd"),
      },
    };
  }, [dateRange]);

  return (
    <Card>
      <CardContent>
        <ListBase
          key={filter ? JSON.stringify(filter) : "all"}
          resource="audits/byCity"
          filter={filter}
          disableSyncWithLocation
          storeKey={false}
          perPage={1000}
          sort={{ field: "city", order: "ASC" }}
        >
          <div className="flex items-center gap-2 mb-3">
            <div className="p-1.5 rounded-lg bg-sky-50 text-sky-600 dark:bg-sky-950/60 dark:text-sky-400">
              <MapPin className="size-5" />
            </div>
            <h2 className="text-xl font-semibold">Audits by City</h2>
          </div>
          <DataTable hasBulkActions={false} rowClick={false} striped className="max-h-[305px] overflow-y-auto">
            <DataTable.Col source="city" className="font-medium" />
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

export default AuditsByCity;


