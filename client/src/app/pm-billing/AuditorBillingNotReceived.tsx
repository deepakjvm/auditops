import {
  AutocompleteInput,
  DataTable,
  List,
  ListPagination,
  ReferenceInput,
  SearchInput,
} from "@/components/admin";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  FileClock,
  Eye,
  Info,
} from "lucide-react";
import { format } from "date-fns";
import { useNavigate } from "react-router";

import { AuditorBillingAggregates } from "./AuditorBillingAggregates";
import { DateRangeInput } from "@/components/admin";

const filters = [
  <SearchInput source="q" placeholder="Search store, code..." alwaysOn key="q" />,
  <ReferenceInput source="cityId" reference="cities" alwaysOn key="cityId">
    <AutocompleteInput placeholder="Filter by city" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="clientId" reference="clients" alwaysOn key="clientId">
    <AutocompleteInput placeholder="Filter by clients" label={false} optionText="name" />
  </ReferenceInput>,
  <DateRangeInput
    source="scheduledDateRange"
    key="scheduledDateRange"
    format={(v: any) => {
      if (v) {
        return {
          from: v.from ? new Date(v.from) : undefined,
          to: v.to ? new Date(v.to) : undefined,
        };
      }
    }}
    parse={(v: any) => {
      if (!v || (!v.from && !v.to)) return undefined;
      return {
        from: v.from ? format(v.from, "yyyy-MM-dd") : undefined,
        to: v.to ? format(v.to, "yyyy-MM-dd") : undefined,
      };
    }}
    alwaysOn
  />,
  <ReferenceInput source="employeeId" reference="internal-auditors" alwaysOn key="employeeId">
    <AutocompleteInput placeholder="Filter by internal auditor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="vendorId" reference="vendors" alwaysOn key="vendorId">
    <AutocompleteInput placeholder="Filter by vendor" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="variableId" reference="variables" alwaysOn key="variableId">
    <AutocompleteInput placeholder="Filter by vendor agent" label={false} optionText="name" />
  </ReferenceInput>,
  <ReferenceInput source="brandId" reference="brands" alwaysOn key="brandId">
    <AutocompleteInput placeholder="Filter by brand" label={false} optionText="name" />
  </ReferenceInput>,
];

export const AuditorBillingNotReceived = () => {
  const navigate = useNavigate();

  return (
    <>
      <div className="mb-3 p-3 bg-amber-50/70 dark:bg-amber-950/30 border border-amber-200 dark:border-amber-900 rounded-lg flex items-center justify-between text-xs text-amber-900 dark:text-amber-200">
        <div className="flex items-center gap-2">
          <Info className="size-4 shrink-0 text-amber-600 dark:text-amber-400" />
          <span>
            These audits are execution-completed on site, but the assigned auditor has not yet submitted their reimbursement claim.
          </span>
        </div>
      </div>

      <List
        resource="audits/billing"
        disableBreadcrumb
        filter={{ billingStatus: "NOT_SUBMITTED" }}
        perPage={25}
        sort={{ field: "scheduledDate", order: "DESC" }}
        pagination={false}
        disableSyncWithLocation
        filters={filters}
        title="Not Received Billing"
      >
        <AuditorBillingAggregates />

        <div className="w-full min-w-0 max-w-full mb-4">
          <DataTable
            rowClick={(id) => `/audits/billing/${id}`}
            hasBulkActions={false}
          >
            <DataTable.Col source="id" label="Audit #" />

            <DataTable.Col
              label="Billing Status"
              source="billing.status"
              render={() => (
                <Badge
                  variant="outline"
                  className="bg-amber-50 text-amber-800 border-amber-300 font-medium text-xs gap-1"
                >
                  <FileClock className="size-3 text-amber-600" />
                  Not Received
                </Badge>
              )}
            />

            <DataTable.Col label="Store" source="store.name" className="font-medium" />
            <DataTable.Col label="Party Code" source="store.code" />
            <DataTable.Col label="Client" source="store.brand.client.name" />
            <DataTable.Col label="City" source="store.city.name" />
            <DataTable.Col source="scheduledDate" label="Audit Date" />
            <DataTable.Col label="Completed Date" source="completed.date" />

            <DataTable.Col
              label="Assigned Auditor"
              source="assignedEmps"
              render={(record: any) => {
                const emp = record.assignedEmps?.[0]?.employee;
                const vVar = (record.assignedAgents || record.assignedVars)?.[0]?.variable;
                const vendor = record.vendor;
                if (emp) {
                  return (
                    <div className="flex flex-col text-xs">
                      <span className="font-medium text-foreground">{emp.name}</span>
                      {emp.phoneNum && (
                        <span className="text-[10px] text-muted-foreground">{emp.phoneNum}</span>
                      )}
                    </div>
                  );
                }
                if (vVar) {
                  return (
                    <div className="flex flex-col text-xs">
                      <span className="font-medium text-foreground">{vVar.name}</span>
                      {vVar.phoneNum && (
                        <span className="text-[10px] text-muted-foreground">{vVar.phoneNum}</span>
                      )}
                    </div>
                  );
                }
                if (vendor) {
                  return (
                    <div className="flex flex-col text-xs">
                      <span className="font-medium text-foreground">{vendor.name}</span>
                      {vendor.phoneNum && (
                        <span className="text-[10px] text-muted-foreground">{vendor.phoneNum}</span>
                      )}
                    </div>
                  );
                }
                return <span className="text-xs text-muted-foreground">—</span>;
              }}
            />

            <DataTable.Col
              label="Submission Status"
              source="billing.submittedAt"
              render={() => (
                <span className="text-xs text-amber-700 dark:text-amber-400 font-medium">
                  Awaiting auditor submission
                </span>
              )}
            />

            <DataTable.Col
              label="Action"
              source="id"
              render={(record: any) => (
                <Button
                  size="sm"
                  variant="outline"
                  className="h-7 text-xs gap-1"
                  onClick={(e) => {
                    e.stopPropagation();
                    navigate(`/audits/billing/${record.id}`);
                  }}
                >
                  <Eye className="size-3" />
                  <span>View Details</span>
                </Button>
              )}
            />
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </List>
    </>
  );
};
