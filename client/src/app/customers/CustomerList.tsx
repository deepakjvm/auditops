import type { ReactNode } from "react";
import {
  useRecordContext,
  FilterLiveForm,
} from "ra-core";
import {
  BooleanField,
  ColumnsButton,
  DataTable,
  ExportButton,
  List,
  ToggleFilterButton,
  TextInput,
  ListPagination,
  CreateButton,
} from "@/components/admin";
import { Badge } from "@/components/ui/badge";
import { Clock, DollarSign, Mail } from "lucide-react";
import {
  endOfYesterday,
  startOfWeek,
  subWeeks,
  startOfMonth,
  subMonths,
} from "date-fns";

import { FullNameField } from "./FullNameField";
import { useIsMobile } from "@/hooks/use-mobile";

const dateTimeFormatter = new Intl.DateTimeFormat(undefined, {
  dateStyle: "medium",
  timeStyle: "short",
});
const smallDateTimeFormatter = new Intl.DateTimeFormat(undefined, {
  dateStyle: "short",
});

export const CustomerList = () => {
  const isMobile = useIsMobile();

  return (
    <List
      perPage={25}
      sort={{ field: "last_seen", order: "DESC" }}
      pagination={false}
      actions={
        <div className="flex items-center gap-2">
          <CreateButton />
          <ColumnsButton />
          <ExportButton />
        </div>
      }
    >
      <div className="flex flex-col md:flex-row gap-4 mb-4">
        <SidebarFilters />
        <div className="flex-1 min-w-0 w-full max-w-full">
          <DataTable>
            <DataTable.Col
              label="Name"
              source="last_name"
            >
              <FullNameField />
            </DataTable.Col>
            <DataTable.Col
              source="nb_orders"
              label="Orders"
              className="hidden md:table-cell text-right"
              render={(record) =>
                record.nb_orders > 0 ? record.nb_orders : ""
              }
            />
            <DataTable.NumberCol
              source="total_spent"
              options={{ style: "currency", currency: "USD" }}
              conditionalClassName={(record) =>
                record.total_spent > 500 && "dark:text-green-500 text-lime-700"
              }
              className="hidden md:table-cell"
            />
            <DataTable.Col
              source="last_seen"
              render={(record) =>
                isMobile
                  ? smallDateTimeFormatter.format(new Date(record.last_seen))
                  : dateTimeFormatter.format(new Date(record.last_seen))
              }
            />
            <DataTable.Col
              source="has_newsletter"
              className="hidden md:table-cell"
            >
              <BooleanField source="has_newsletter" />
            </DataTable.Col>
            <DataTable.Col
              label="Segments"
              className="hidden md:table-cell"
            >
              <SegmentList />
            </DataTable.Col>
          </DataTable>
          <ListPagination className="justify-start mt-2" />
        </div>
      </div>
    </List>
  );
};

const SegmentList = () => {
  const record = useRecordContext();
  if (!record || !record.groups) {
    return null;
  }
  return (
    <div className="flex flex-wrap gap-1">
      {record.groups.map((segment: string) => (
        <Badge variant="outline" key={segment}>
          {segment}
        </Badge>
      ))}
    </div>
  );
};

const SidebarFilters = () => {
  return (
    <div className="min-w-48 hidden md:block">
      <FilterLiveForm>
        <TextInput
          source="q"
          placeholder="Search"
          label={false}
          className="mb-6"
        />
      </FilterLiveForm>
      <FilterCategory
        icon={<Clock size={16} />}
        label="Last visited"
      >
        <ToggleFilterButton
          label="Today"
          value={{
            last_seen_gte: endOfYesterday().toISOString(),
            last_seen_lte: undefined,
          }}
        />
        <ToggleFilterButton
          label="This week"
          value={{
            last_seen_gte: startOfWeek(new Date()).toISOString(),
            last_seen_lte: undefined,
          }}
        />
        <ToggleFilterButton
          label="Last week"
          value={{
            last_seen_gte: subWeeks(startOfWeek(new Date()), 1).toISOString(),
            last_seen_lte: startOfWeek(new Date()).toISOString(),
          }}
        />
        <ToggleFilterButton
          label="This month"
          value={{
            last_seen_gte: startOfMonth(new Date()).toISOString(),
            last_seen_lte: undefined,
          }}
        />
        <ToggleFilterButton
          label="Last month"
          value={{
            last_seen_gte: subMonths(startOfMonth(new Date()), 1).toISOString(),
            last_seen_lte: startOfMonth(new Date()).toISOString(),
          }}
        />
        <ToggleFilterButton
          label="Earlier"
          value={{
            last_seen_gte: undefined,
            last_seen_lte: subMonths(startOfMonth(new Date()), 1).toISOString(),
          }}
        />
      </FilterCategory>
      <FilterCategory
        icon={<DollarSign size={16} />}
        label="Has ordered"
      >
        <ToggleFilterButton
          label="Yes"
          value={{
            nb_orders_gte: 1,
            nb_orders_lte: undefined,
          }}
        />
        <ToggleFilterButton
          label="No"
          value={{
            nb_orders_gte: undefined,
            nb_orders_lte: 0,
          }}
        />
      </FilterCategory>
      <FilterCategory
        icon={<Mail size={16} />}
        label="Has newsletter"
      >
        <ToggleFilterButton
          label="Yes"
          value={{ has_newsletter: true }}
        />
        <ToggleFilterButton
          label="No"
          value={{ has_newsletter: false }}
        />
      </FilterCategory>

    </div>
  );
};

const FilterCategory = ({
  icon,
  label,
  children,
}: {
  icon: ReactNode;
  label: string;
  children?: ReactNode;
}) => (
  <>
    <h3 className="flex flex-row items-center gap-2 mb-1 font-bold text-sm">
      {icon}
      {label}
    </h3>
    <div className="flex flex-col items-start ml-3 mb-4">{children}</div>
  </>
);
