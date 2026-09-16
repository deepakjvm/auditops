import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
} from "@/components/admin";

import { useCallback } from "react";
import { matchPath, useLocation, useNavigate } from "react-router";
import { UserPlus, X } from "lucide-react";
import { format } from "date-fns";

import { Button } from "@/components/ui/button";
import {
  Sidebar,
  SidebarContent,
  SidebarHeader,
  SidebarProvider,
} from "@/components/ui/sidebar";
import { Aggregates } from "./Aggregates";
import { AssignAuditors } from "./AssignAuditors";
import { DateRangeInput } from "./DateRangeInput";

const overviewFilters = [
  <ReferenceInput source="cityId" reference="cities" alwaysOn>
    <AutocompleteInput placeholder="Filter by city" label={false} />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn>
    <AutocompleteInput placeholder="Filter by clients" label={false} />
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

export const Overview = () => {
  const location = useLocation();
  const navigate = useNavigate();
  const match =
    matchPath("/audits/scheduled/assignAuditors", location.pathname) ||
    matchPath("audits/scheduled/:id", location.pathname);

  const handleClose = useCallback(() => {
    navigate(`/audits/scheduled`);
  }, [navigate]);

  return (
    <div>
      <List
        resource="audits/scheduled"
        disableSyncWithLocation
        filters={overviewFilters}
        pagination={false}
        perPage={25}
        sort={{ field: "store.name", order: "ASC" }}
        title="Scheduled audits"
      >
        <Aggregates />

        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable
              rowClick=""
              bulkActionButtons={
                <>
                  <Button
                    variant="outline"
                    onClick={() => {
                      navigate("/audits/scheduled/assignAuditors");
                    }}
                    className="cursor-pointer"
                  >
                    <UserPlus />
                    {"Assign auditors"}
                  </Button>
                </>
              }
            >
              <DataTable.Col source="id" />
              <DataTable.Col label="Store" source="store.name" />
              <DataTable.Col label="Client" source="store.brand.client.name" />
              <DataTable.Col label="Brand" source="store.brand.name" />
              <DataTable.Col label="City" source="store.city.name" />
              <DataTable.Col
                label="Scheduled date"
                source="scheduledDate"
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
                  redirectLocation="overview"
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
