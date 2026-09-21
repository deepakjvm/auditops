import { ListBase } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";
import { Calendar } from "lucide-react";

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
          <DataTable hasBulkActions={false} striped className="max-h-[305px] overflow-y-auto">
            <DataTable.Col label="Scheduled" source="scheduledDate" />
            <DataTable.Col source="store" className="font-medium" />
            <DataTable.Col source="city" />
            <DataTable.Col source="client" />
            <DataTable.Col
              source="employees"
              label="Employees"
              render={(record: any) =>
                record.internalEmployees?.join(", ") ||
                record.employees?.join(", ") ||
                ""
              }
            />
            <DataTable.Col source="vendor" />
          </DataTable>
        </ListBase>
      </CardContent>
    </Card>
  );
};

export default AuditsForNext7Days;
