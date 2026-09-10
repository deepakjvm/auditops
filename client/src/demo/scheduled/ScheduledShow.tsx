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

import { useCallback } from "react";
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
import {
  Sidebar,
  SidebarContent,
  SidebarHeader,
  SidebarProvider,
} from "@/components/ui/sidebar";

import { AssignAuditors } from "./AssignAuditors";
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

export const ScheduledShow = () => {
  const { clientId } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  const match = matchPath(
    "/audits/scheduled/forClient/:clientId/assignAuditors",
    location.pathname,
  );

  const handleClose = useCallback(() => {
    navigate(`forClient/${clientId}`);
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
        disableBreadcrumb
        disableSyncWithLocation
        filter={{ clientId }}
        filters={filters}
        pagination={false}
        perPage={25}
        sort={{ field: "scheduledDate", order: "ASC" }}
        title="Scheduled audits for client"
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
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
              rowClick="edit"
            >
              <DataTable.Col source="id" />
              <DataTable.Col label="Party name" source="store.name" />
              <DataTable.Col source="store.code" />
              <DataTable.Col label="Phone no." source="store.phoneNum" />
              <DataTable.Col label="Stockist type" source="store.stockistType" />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col label="Zone" source="store.city.zone" />
              <DataTable.Col label="Scheduled date" source="scheduledDate" />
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
                <AssignAuditors
                  redirectLocation={
                    match.pathname.includes("forClient")
                      ? "forClient"
                      : "overview"
                  }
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
