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
import { RecordRepresentation } from "ra-core";
import { format } from "date-fns";

import { DateRangeInput } from "./DateRangeInput";

const filters = [
  <SearchInput source="q" alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    format={(v: any) => {
      if (v) {
        return { from: new Date(v.from), to: new Date(v.to) };
      }
    }}
    parse={(v: any) => {
      return {
        from: format(v.from, "yyyy-MM-dd"),
        to: format(v.to, "yyyy-MM-dd"),
      };
    }}
    alwaysOn
  />,
  <ReferenceInput source="employeeId" reference="employees" alwaysOn>
    <AutocompleteInput placeholder="Filter by employee" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="vendorId" reference="vendors" alwaysOn>
    <AutocompleteInput placeholder="Filter by vendor" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="variableId" reference="variables" alwaysOn>
    <AutocompleteInput placeholder="Filter by variable" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} />
  </ReferenceInput>,
];

export const CompletedShow = () => {
  const { clientId } = useParams();

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Dashboard</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/audits/completed">Completed audits</Link>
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
        resource={`audits/completed/forClient/${clientId}`}
        sort={{ field: "scheduledDate", order: "DESC" }}
        title="Completed audits for client"
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable hasBulkActions={false} rowClick="">
              <DataTable.Col source="id" />
              <DataTable.Col source="store.name" label="Party name" />
              <DataTable.Col source="store.code" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col source="store.city.name" label="City" />
              <DataTable.Col source="scheduledDate" label="Scheduled date" />

              <DataTable.Col
                label="Internal employees"
                source="assignedEmps"
                render={(record: any) => (
                  <>
                    {record.assignedEmps?.map((av: any, i: number) => (
                      <span key={av.employee?.id ?? i} title={av.employee?.phoneNum}>
                        {i > 0 && ", "}
                        {av.employee?.name}
                      </span>
                    ))}
                  </>
                )}
              />

              <DataTable.Col label="Vendor" source="vendor.name" />

              <DataTable.Col
                label="Variables"
                source="assignedVars"
                render={(record: any) => (
                  <>
                    {record.assignedVars?.map((av: any, i: number) => (
                      <span key={av.variable?.id ?? i} title={av.variable?.phoneNum}>
                        {i > 0 && ", "}
                        {av.variable?.name}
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
