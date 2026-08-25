import { useCallback } from "react";
import { RecordRepresentation, useCreatePath } from "ra-core";
import {
  AutocompleteInput,
  Breadcrumb,
  BulkExportButton,
  DataTable,
  List,
  ListPagination,
  RecordField,
  ReferenceInput,
  SearchInput,
  Show,
} from "@/components/admin";
import {
  Sidebar,
  SidebarProvider,
  SidebarHeader,
  SidebarContent,
} from "@/components/ui/sidebar";
import {
  Link,
  matchPath,
  useLocation,
  useNavigate,
  useParams,
} from "react-router";
import { X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { DateRangeInput } from "./DateRangeInput";
import { format } from "date-fns";

import AssignedEdit from "./AssignedEdit";

const AssignedShow = () => {
  const { clientId: clientId } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  const match = matchPath(
    "/audits/assigned/forClient/:clientId/audit/:id",
    location.pathname,
  );
  const createPath = useCreatePath();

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
          to: format(v.to, "yyyy-MM-dd")
        };
      }}
      alwaysOn
    />,
  ];

  const handleClose = useCallback(() => {
    navigate(`/audits/assigned/forClient/${clientId}`);
  }, [navigate, clientId]);

  return (
    <div>
      <Show resource="clients" id={clientId} disableBreadcrumb>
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
        perPage={25}
        sort={{ field: "store.name", order: "ASC" }}
        filter={{ clientId: clientId }}
        filters={filters}
        pagination={false}
        resource="audits/assigned/forClient"
        title="Assigned audits"
        disableBreadcrumb
        disableSyncWithLocation
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable
              rowClick={(id) => {
                navigate(
                  createPath({
                    resource: `audits/assigned/forClient/${clientId}/audit`,
                    id,
                    type: "edit",
                  }),
                );
                return false;
              }}
              rowClassName={(record) => {
                return match && match.params.id === record.id ? "bg-input" : "";
              }}
              bulkActionButtons={
                <>
                  <BulkExportButton />
                </>
              }
            >
              <DataTable.Col source="store.name" label="Party name" />
              <DataTable.Col source="city.name" label="City" />
              <DataTable.Col source="scheduledDate" label="Scheduled date" />
              <DataTable.Col
                label="Internal employees"
                source="assignedEmps"
                render={(record) =>
                  record.assignedEmps.map((ae) => ae.employee.name).join(", ")
                }
              />
              <DataTable.Col label="Vendor" source="vendor.name" />
              <DataTable.Col
                label="Vendor employees"
                source="assignedVars"
                render={(record) =>
                  record.assignedVars.map((av) => av.variable.name).join(", ")
                }
              />
            </DataTable>
            <ListPagination className="justify-start mt-2" />
          </div>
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
                <AssignedEdit
                  id={(match as any).params.id}
                  onCancel={handleClose}
                />
              </SidebarContent>
            </>
          )}
        </Sidebar>
      </SidebarProvider>
    </div>
  );
};

export default AssignedShow;
