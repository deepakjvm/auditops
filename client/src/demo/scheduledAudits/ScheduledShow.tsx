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
import { RecordRepresentation, useCreatePath, FilterLiveForm } from "ra-core";
import {
  Link,
  matchPath,
  useLocation,
  useParams,
  useNavigate,
} from "react-router";
import {
  Sidebar,
  SidebarContent,
  SidebarHeader,
  SidebarProvider,
} from "@/components/ui/sidebar";
import { Button } from "@/components/ui/button";

import ScheduledEdit from "./ScheduledEdit";
import { useCallback, useState } from "react";
import { CalendarIcon, X } from "lucide-react";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { Calendar } from "@/components/ui/calendar";
import { addDays, format } from "date-fns";
import { DateRange } from "react-day-picker";

const ScheduledShow = () => {
  const { clientId: clientId } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  const match = matchPath(
    "/audits/scheduled/forClient/:clientId/audit/:id",
    location.pathname,
  );
  const createPath = useCreatePath();
  const [date, setDate] = useState<DateRange | undefined>({
    from: new Date(),
    to: addDays(new Date(), 7)
  });

  const handleClose = useCallback(() => {
    navigate(`/audits/scheduled/forClient/${clientId}`);
  }, [navigate, clientId]);

  return (
    <div>
      <Show resource="clients" id={clientId} disableBreadcrumb>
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
        filters={[
          <SearchInput source="q" alwaysOn />,
          <ReferenceInput source="cityId" reference="cities" alwaysOn>
            <AutocompleteInput placeholder="Filter by city" label={false} />
          </ReferenceInput>,
          <FilterLiveForm>
            <Popover>
              <PopoverTrigger>
                <Button
                  variant={"outline"}
                  data-empty={!date}
                  className="justify-start px-2.5 font-normal"
                >
                  <CalendarIcon data-icon="inline-start" />
                  {date?.from ? (
                    date.to ? (
                      <>
                        {format(date.from, "LLL dd, y")} - {" "}
                        {format(date.to, "LLL dd, y")}
                      </>
                    ) : (
                      format(date.from, "LLL dd, y")
                    )
                  ) : (
                    <span>Pick a date</span>
                  )}
                </Button>
              </PopoverTrigger>
              <PopoverContent className="w-auto p-0" align="start">
                <Calendar
                  mode="range"
                  defaultMonth={date?.from}
                  selected={date}
                  onSelect={setDate}
                  numberOfMonths={2}
                />
              </PopoverContent>
            </Popover>,
          </FilterLiveForm>
        ]}
        pagination={false}
        resource="audits/scheduled/forClient"
        title="Scheduled audits"
        disableBreadcrumb
        disableSyncWithLocation
      >
        <div className="flex flex-row gap-4 mb-4">
          <div className="lg:w-4xl">
            <DataTable
              rowClick={(id) => {
                navigate(
                  createPath({
                    resource: `audits/scheduled/forClient/${clientId}/audit`,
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
              <DataTable.Col source="store.phoneNum" label="Phone no." />
              <DataTable.Col
                source="store.stockistType"
                label="Stockist type"
              />
              <DataTable.Col source="store.city.name" label="City" />
              <DataTable.Col source="store.city.state" label="State" />
              <DataTable.Col source="store.city.zone" label="Zone" />
              <DataTable.Col
                source="ongoing.scheduledDate"
                label="Scheduled date"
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
                <ScheduledEdit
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

export default ScheduledShow;
