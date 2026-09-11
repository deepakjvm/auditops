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

import { Link, useParams, } from "react-router";
import { format } from "date-fns";

import { DateRangeInput } from "./DateRangeInput";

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

export const ProformaAudits = () => {
  const { proformaId } = useParams();

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Dashboard</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/proformas">Proforma Invoices</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/proformas/forClient">forClient</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          Audits
        </Breadcrumb.Item>
      </Breadcrumb>

      <Show resource="proformas" id={proformaId} disableBreadcrumb>
        <div className="flex flex-col gap-4 mb-4">
          <RecordField label="PI No." source="number" />
          <RecordField source="amount" />
          <RecordField source="creationDate" />
        </div>
      </Show>

      <List
        disableBreadcrumb
        disableSyncWithLocation
        filters={filters}
        pagination={false}
        perPage={25}
        resource={`proformas/${proformaId}/audits`}
        sort={{ field: "id", order: "ASC" }}
        title="Audits for proforma"
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable
              hasBulkActions={false}
              rowClick=""
            >
              <DataTable.Col source="id" />
              <DataTable.Col label="Party name" source="store.name" />
              <DataTable.Col source="store.code" />
              <DataTable.Col label="Client" source="store.brand.client.name" />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col label="Zone" source="store.city.zone" />
              <DataTable.Col label="Soh" source="stockQty" />
              <DataTable.Col source="scheduledDate" />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
        </div>
      </List>
    </div>
  );
};
