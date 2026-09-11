import { RecordRepresentation } from "ra-core";
import {
  AutocompleteInput,
  Breadcrumb,
  DataTable,
  List,
  ListPagination,
  RecordField,
  ReferenceInput,
  SearchInput,
  Show,
} from "@/components/admin";
import {
  Link,
  useParams,
} from "react-router";
import { DateRangeInput } from "./DateRangeInput";
import { format } from "date-fns";

const filters = [
  <SearchInput source="q" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    format={(v) => {
      if (v) {
        return { from: new Date(v.from), to: new Date(v.to) };
      }
    }}
    parse={(v) => {
      return {
        from: format(v.from, "yyyy-MM-dd"),
        to: format(v.to, "yyyy-MM-dd"),
      };
    }}
    alwaysOn
  />,
];

export const AssignedShow = () => {
  const { clientId } = useParams();

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Dashboard</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/audits/assigned">Assigned audits</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          Client "<RecordRepresentation />"
        </Breadcrumb.Item>
      </Breadcrumb>

      <Show disableBreadcrumb id={clientId} resource="clients">
        <div className="flex flex-col gap-4 mb-4">
          <RecordField source="name" label="Client" />
          <RecordField
            label="Regional business manager"
            source="regionalBizMgr"
          />
          <RecordField source="rbmNum" label="RBM phone no." />
        </div>
      </Show>

      <List
        disableBreadcrumb
        disableSyncWithLocation
        filters={filters}
        pagination={false}
        perPage={25}
        resource={`audits/assigned/forClient/${clientId}`}
        sort={{ field: "scheduledDate", order: "ASC" }}
        title="Assigned audits for client"
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable hasBulkActions={false} rowClick="" >
              <DataTable.Col source="id" />
              <DataTable.Col source="store.name" label="Party name" />
              <DataTable.Col source="store.code" />
              <DataTable.Col source="store.city.name" label="City" />
              <DataTable.Col source="scheduledDate" label="Scheduled date" />

              <DataTable.Col
                label="Internal employees"
                source="assignedEmps"
                render={(record) => (
                  <>
                    {record.assignedEmps.map((av, i) => (
                      <span key={av.employee.id} title={av.employee.phoneNum}>
                        {i > 0 && ", "}
                        {av.employee.name}
                      </span>
                    ))}
                  </>
                )}
              />

              <DataTable.Col label="Vendor" source="vendor.name" />

              <DataTable.Col
                label="Vendor employees"
                source="assignedVars"
                render={(record) => (
                  <>
                    {record.assignedVars.map((av, i) => (
                      <span key={av.variable.id} title={av.variable.phoneNum}>
                        {i > 0 && ", "}
                        {av.variable.name}
                      </span>
                    ))}
                  </>
                )}
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
        </div>
      </List>
    </div>
  );
};
