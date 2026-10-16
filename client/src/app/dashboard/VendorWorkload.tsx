import { useMemo } from "react";
import { ListBase } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";
import { Truck } from "lucide-react";
import type { DateRange } from "react-day-picker";
import { format } from "date-fns";

interface VendorWorkloadProps {
  dateRange?: DateRange;
  pmId?: number;
}

const VendorWorkload = ({ dateRange, pmId }: VendorWorkloadProps) => {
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
          resource="vendors/workload"
          filter={filter}
          disableSyncWithLocation
          storeKey={false}
          perPage={1000}
          sort={{ field: "name", order: "ASC" }}
        >
          <div className="flex items-center gap-2 mb-3">
            <div className="p-1.5 rounded-lg bg-amber-50 text-amber-600 dark:bg-amber-950/60 dark:text-amber-400">
              <Truck className="size-5" />
            </div>
            <h2 className="text-xl font-semibold">Vendor work summary</h2>
          </div>
          <DataTable hasBulkActions={false} rowClick={false} striped className="max-h-[305px] overflow-y-auto">
            <DataTable.Col source="name" className="font-medium" />
            <DataTable.Col source="variables" label="Vendor Agents" />
            <DataTable.Col source="today" />
            <DataTable.Col source="assigned" />
            <DataTable.Col source="completed" />
          </DataTable>
        </ListBase>
      </CardContent>
    </Card>
  );
};

export default VendorWorkload;


