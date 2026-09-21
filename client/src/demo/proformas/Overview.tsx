import {
  AutocompleteInput,
  Breadcrumb,
  CreateButton,
  DataTable,
  ExportButton,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { Link } from "react-router";
import { format, parseISO } from "date-fns";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";

import { Aggregates } from "./Aggregates";

interface TruncatedListCellProps {
  items?: string[] | string;
  maxWidth?: string;
}

const TruncatedListCell = ({
  items,
  maxWidth = "max-w-48",
}: TruncatedListCellProps) => {
  if (!items) return null;
  const text = Array.isArray(items) ? items.join(", ") : String(items);
  if (!text) return null;

  return (
    <Tooltip>
      <TooltipTrigger asChild>
        <span className={`block ${maxWidth} truncate cursor-default`}>
          {text}
        </span>
      </TooltipTrigger>
      <TooltipContent className="max-w-xs break-words">
        <p>{text}</p>
      </TooltipContent>
    </Tooltip>
  );
};

const overviewFilters = [
  <SearchInput source="q" placeholder="Search PI no." alwaysOn />,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by client" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} />
  </ReferenceInput>,
];

export const Overview = () => {
  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Dashboard</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/proformas">Proforma invoices</Link>
        </Breadcrumb.Item>
      </Breadcrumb>

      <List
        actions={
          <div className="flex items-center gap-2">
            <CreateButton resource="proformas" label="Create PI" />
            <ExportButton />
          </div>
        }
        disableBreadcrumb
        disableSyncWithLocation
        filters={overviewFilters}
        perPage={25}
        pagination={false}
        resource="proformas"
        sort={{ field: "id", order: "DESC" }}
        title="Proforma Invoices Overview"
      >
        <Aggregates />

        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-6xl">
            <DataTable
              hasBulkActions={false}
              rowClick={(id) => `/proformas/${id}/audits`}
            >
              <DataTable.Col label="PI No." source="proformaNum" />
              <DataTable.Col label="Client" source="clientName" />
              <DataTable.Col
                source="proformaAmt"
                label="PI Amount"
                render={(record) =>
                  new Intl.NumberFormat("en-IN", {
                    style: "currency",
                    currency: "INR",
                  }).format(record.proformaAmt)
                }
              />
              <DataTable.Col
                label="Brand"
                source="brands"
                className="max-w-48"
                render={(record) => <TruncatedListCell items={record.brands} />}
              />
              <DataTable.Col
                label="Audit type"
                source="auditTypes"
                className="max-w-48"
                render={(record) => (
                  <TruncatedListCell items={record.auditTypes} />
                )}
              />
              <DataTable.Col label="Audits" source="auditsCnt" />
              <DataTable.Col
                source="proformaGst"
                label="GST"
                render={(record) =>
                  new Intl.NumberFormat("en-IN", {
                    style: "currency",
                    currency: "INR",
                  }).format(record.proformaGst)
                }
              />
              <DataTable.Col
                label="Created"
                source="creationDate"
                render={(record) =>
                  record.creationDate
                    ? format(parseISO(record.creationDate), "MMMM yyyy")
                    : null
                }
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
        </div>
      </List>
    </div>
  );
};
