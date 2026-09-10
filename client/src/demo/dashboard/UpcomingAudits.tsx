import { ListBase } from "ra-core";
import { DataTable } from "@/components/admin";
import { Card, CardContent } from "@/components/ui/card";

const UpcomingAudits = () => {
  return (
    <Card>
      <CardContent>
        <ListBase resource="audits/upcoming" >
          <h2 className="text-xl mb-2">Upcoming Audits</h2>
          <DataTable hasBulkActions={false} className="max-h-[305px] overflow-y-auto">
            <DataTable.Col label="Scheduled" source="scheduledDate" />
            <DataTable.Col source="store" />
            <DataTable.Col source="city" />
            <DataTable.Col source="client" />
            <DataTable.Col source="employees" />
            <DataTable.Col source="vendor" />
          </DataTable>
        </ListBase>
      </CardContent>
    </Card>
  );
};

export default UpcomingAudits;
