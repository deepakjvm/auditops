import { ListBase } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";

const AuditsByCity = () => {
  return (
    <Card>
      <CardContent>
        <ListBase resource="employees/workload" >
          <h2 className="text-xl mb-2">Auditor work summary</h2>
          <DataTable hasBulkActions={false} className="max-h-[305px] overflow-y-auto">
            <DataTable.Col source="name" />
            <DataTable.Col source="today" />
            <DataTable.Col source="assigned" />
            <DataTable.Col source="completed" />
          </DataTable>
        </ListBase>
      </CardContent>
    </Card>
  );
};

export default AuditsByCity;
