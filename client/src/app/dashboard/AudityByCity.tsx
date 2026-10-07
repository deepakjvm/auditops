import { ListBase } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";

const AuditsByCity = () => {
  return (
    <Card>
      <CardContent>
        <ListBase resource="audits/byCity" >
          <h2 className="text-xl mb-2">Audits by City</h2>
          <DataTable hasBulkActions={false} rowClick={false} className="max-h-[305px] overflow-y-auto">
            <DataTable.Col source="city" />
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
