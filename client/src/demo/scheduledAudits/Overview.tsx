import {
  AutocompleteInput,
  BulkExportButton,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
} from "@/components/admin";
import { Aggregates } from "./Aggregates";
import { matchPath, useLocation, useNavigate } from "react-router";
import { useCreatePath } from "ra-core";
import { useCallback } from "react";
import {
  Sidebar,
  SidebarContent,
  SidebarHeader,
  SidebarProvider,
} from "@/components/ui/sidebar";
import { X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { AssignAuditors } from "./AssignAuditors";

const overviewFilters = [
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} />
  </ReferenceInput>,
];

export const Overview = () => {
  const location = useLocation();
  const navigate = useNavigate();
  const match = matchPath("audits/scheduled/:id", location.pathname);
  const createPath = useCreatePath();

  const handleClose = useCallback(() => {
    navigate(`/audits/scheduled`);
  }, [navigate]);

  return (
    <div>
      <List
        resource="audits/scheduled"
        perPage={25}
        sort={{ field: "store.name", order: "ASC" }}
        pagination={false}
        disableSyncWithLocation
        filters={overviewFilters}
      >
        <Aggregates />

        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable
              rowClick={(id) => {
                navigate(
                  createPath({
                    resource: `audits/scheduled`,
                    id,
                    type: "edit",
                  }),
                );
                return false;
              }}
              rowClassName={(record) => {
                return match && match.params.id === record.id.toString()
                  ? "bg-input"
                  : "";
              }}
              bulkActionButtons={
                <>
                  <BulkExportButton />
                </>
              }
            >
              <DataTable.Col label="Store" source="store.name" />
              <DataTable.Col label="Client" source="client.name" />
              <DataTable.Col label="City" source="city.name" />
              <DataTable.Col
                label="Scheduled date"
                source="ongoing.scheduledDate"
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
                <AssignAuditors
                  id={(match as any).params.id}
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
