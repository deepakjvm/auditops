import { ListBase } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";
import { MapPin } from "lucide-react";

const AuditsByCity = () => {
  return (
    <Card>
      <CardContent>
        <ListBase resource="audits/byCity">
          <div className="flex items-center gap-2 mb-3">
            <div className="p-1.5 rounded-lg bg-sky-50 text-sky-600 dark:bg-sky-950/60 dark:text-sky-400">
              <MapPin className="size-5" />
            </div>
            <h2 className="text-xl font-semibold">Audits by City</h2>
          </div>
          <DataTable hasBulkActions={false} striped className="max-h-[305px] overflow-y-auto">
            <DataTable.Col source="city" className="font-medium" />
            <DataTable.Col source="pending" />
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

