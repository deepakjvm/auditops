import {
  AutocompleteInput,
  Breadcrumb,
  DataTable,
  EditButton,
  List,
  ListPagination,
  RecordField,
  ReferenceInput,
  SearchInput,
  Show,
} from "@/components/admin";

import { useCallback, useState } from "react";
import {
  Link,
  matchPath,
  useLocation,
  useParams,
  useNavigate,
} from "react-router";
import { RecordRepresentation } from "ra-core";
import { UserPlus, X } from "lucide-react";
import { format } from "date-fns";
import { Button } from "@/components/ui/button";
import { formatStockistType } from "@/lib/formatters";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import {
  Sidebar,
  SidebarContent,
  SidebarHeader,
  SidebarProvider,
} from "@/components/ui/sidebar";

import { AssignAuditors } from "./AssignAuditors";
import { DateRangeInput } from "./DateRangeInput";

const filters = [
  <SearchInput source="q" placeholder="Search party" alwaysOn />,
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
  <ReferenceInput source="brandId" reference="brands" alwaysOn>
    <AutocompleteInput placeholder="Filter by brand" label={false} />
  </ReferenceInput>,
];

export const ScheduledShow = () => {
  const { clientId } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  const [selectedAuditId, setSelectedAuditId] = useState<number | string | null>(null);
  const match = matchPath(
    "/audits/scheduled/forClient/:clientId/assignAuditors",
    location.pathname,
  );

  const handleClose = useCallback(() => {
    navigate(`/audits/scheduled/forClient/${clientId}`);
  }, [navigate, clientId]);

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Dashboard</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/audits/scheduled">Scheduled audits</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          Client "<RecordRepresentation />"
        </Breadcrumb.Item>
      </Breadcrumb>

      <Show disableBreadcrumb id={clientId} resource="clients">
        <div className="flex flex-col gap-4 mb-4">
          <RecordField label="Client" source="name" />
          <RecordField
            label="Regional business manager"
            source="regionalBizMgr"
          />
          <RecordField label="RBM phone no." source="rbmNum" />
        </div>
      </Show>

      <List
        resource="audits/scheduled"
        disableBreadcrumb
        disableSyncWithLocation
        filter={{ clientId }}
        filters={filters}
        pagination={false}
        perPage={25}
        sort={{ field: "scheduledDate", order: "ASC" }}
        title="Scheduled audits for client"
      >
        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
              bulkActionButtons={
                <>
                  <Button
                    variant="outline"
                    onClick={() => {
                      navigate(`/audits/scheduled/forClient/${clientId}/assignAuditors`);
                    }}
                    className="cursor-pointer"
                  >
                    <UserPlus />
                    {"Assign auditors"}
                  </Button>
                </>
              }
              rowClick={(id) => {
                setSelectedAuditId(id);
                return false;
              }}
            >
              <DataTable.Col source="id" />
              <DataTable.Col label="Store" source="store.name" />
              <DataTable.Col source="store.code" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col
                label="Stockist type"
                source="store.stockistType"
                render={(record: any) =>
                  formatStockistType(record?.store?.stockistType)
                }
              />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col label="Zone" source="store.city.zone" />
              <DataTable.Col label="Scheduled date" source="scheduledDate" />
              <DataTable.Col
                label="Actions"
                className="text-right"
                render={(record) => (
                  <div
                    className="flex items-center justify-end gap-1"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <EditButton record={record} />
                  </div>
                )}
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
        </div>
      </List>

      <SidebarProvider
        open={!!match}
        style={{
          // @ts-ignore
          "--sidebar-width": "25rem",
          "--sidebar-width-mobile": "20rem",
        }}
        className="min-h-0 h-auto"
      >
        <Sidebar collapsible="offcanvas" variant="sidebar" side="right">
          {!!match && (
            <>
              <SidebarHeader>
                <h3 className="flex justify-between items-center text-lg font-semibold mb-1 ml-1">
                  {"Assign auditors"}
                  <Button
                    variant="ghost"
                    size="icon"
                    onClick={handleClose}
                    className="cursor-pointer"
                  >
                    <X className="h-4 w-4" />
                  </Button>
                </h3>
              </SidebarHeader>
              <SidebarContent className="px-4 pt-1 pb-4">
                <AssignAuditors
                  redirectLocation="forClient"
                  onCancel={handleClose}
                />
              </SidebarContent>
            </>
          )}
        </Sidebar>
      </SidebarProvider>
      <AuditDetailsSheet
        auditId={selectedAuditId}
        open={!!selectedAuditId}
        onClose={() => setSelectedAuditId(null)}
      />
    </div>
  );
};
