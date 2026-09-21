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

import { RecordRepresentation } from "ra-core";
import { Link, useParams } from "react-router";
import { format, parseISO } from "date-fns";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";

interface TruncatedListCellProps {
  items?: string[] | string;
  maxWidth?: string;
}

const filters = [
  <SearchInput source="q" placeholder="Search PI no." alwaysOn />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
];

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

export const ProformaShow = () => {
  const { clientId } = useParams();

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Dashboard</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/proformas">Proforma invoices</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          Client "<RecordRepresentation />"
        </Breadcrumb.Item>
      </Breadcrumb>

      <Show resource="clients" id={clientId} disableBreadcrumb>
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
        filter={{ clientId }}
        filters={filters}
        pagination={false}
        perPage={25}
        resource={`proformas/forClient/${clientId}`}
        sort={{ field: "proformaNum", order: "ASC" }}
        title="Proformas for client"
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable
              hasBulkActions={false}
              rowClick={(id) => `/proformas/${id}/audits`}
            >
              <DataTable.Col label="PI no." source="proformaNum" />
              <DataTable.Col
                source="proformaAmt"
                label="PI amount"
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
