import { ListBase } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";
import { Truck } from "lucide-react";

const VendorWorkload = () => {
  return (
    <Card>
      <CardContent>
        <ListBase resource="vendors/workload">
          <div className="flex items-center gap-2 mb-3">
            <div className="p-1.5 rounded-lg bg-amber-50 text-amber-600 dark:bg-amber-950/60 dark:text-amber-400">
              <Truck className="size-5" />
            </div>
            <h2 className="text-xl font-semibold">Vendor work summary</h2>
          </div>
          <DataTable hasBulkActions={false} striped className="max-h-[305px] overflow-y-auto">
            <DataTable.Col source="name" className="font-medium" />
            <DataTable.Col source="assigned" />
            <DataTable.Col source="variables" />
            <DataTable.Col source="today" />
            <DataTable.Col source="completed" />
          </DataTable>
        </ListBase>
      </CardContent>
    </Card>
  );
};

export default VendorWorkload;

