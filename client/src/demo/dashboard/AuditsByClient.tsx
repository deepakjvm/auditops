import { ListBase } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";
import { Building2 } from "lucide-react";

const AuditsByClient = () => {
  return (
    <Card>
      <CardContent>
        <ListBase resource="audits/byClient">
          <div className="flex items-center gap-2 mb-3">
            <div className="p-1.5 rounded-lg bg-indigo-50 text-indigo-600 dark:bg-indigo-950/60 dark:text-indigo-400">
              <Building2 className="size-5" />
            </div>
            <h2 className="text-xl font-semibold">Audits by Client</h2>
          </div>
          <DataTable hasBulkActions={false} striped className="max-h-[305px] overflow-y-auto">
            <DataTable.Col source="client" className="font-medium" />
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

export default AuditsByClient;

