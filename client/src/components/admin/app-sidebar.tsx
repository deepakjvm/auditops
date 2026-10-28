import { createElement } from "react";
import {
  useCanAccess,
  useCreatePath,
  useGetResourceLabel,
  useHasDashboard,
  usePermissions,
  useResourceDefinitions,
  useTranslate,
  LinkBase,
  useMatch,
} from "ra-core";
import {
  Sidebar,
  SidebarContent,
  SidebarFooter,
  SidebarGroup,
  SidebarGroupContent,
  SidebarHeader,
  SidebarMenu,
  SidebarMenuButton,
  SidebarMenuItem,
  SidebarMenuSub,
  SidebarMenuSubButton,
  SidebarMenuSubItem,
  useSidebar,
} from "@/components/ui/sidebar";
import { Skeleton } from "@/components/ui/skeleton";
import { House, List, Shell, Upload, FileSpreadsheet, CalendarClock } from "lucide-react";

const HIDDEN_PM_SIDEBAR_LABELS = new Set([
  "Pending audits",
  "Scheduled audits",
  "Unscheduled audits",
  "Unassigned audits",
  "Assigned audits",
  "In-Review audits",
  "Completed audits",
  "Cancelled audits",
  "Auditor billing",
  "Completed billing",
]);

/**
 * Navigation sidebar displaying menu items, allowing users to navigate between different sections of the application.
 *
 * The sidebar can collapse to an icon-only view and renders as a collapsible drawer on mobile devices.
 * It automatically includes links to the dashboard (if defined) and all list views defined in Resource components.
 *
 * Included in the default Layout component
 *
 * @see {@link https://marmelab.com/shadcn-admin-kit/docs/appsidebar AppSidebar documentation}
 * @see {@link https://ui.shadcn.com/docs/components/sidebar shadcn/ui Sidebar component}
 * @see layout.tsx
 */
export function AppSidebar() {
  const hasDashboard = useHasDashboard();
  const resources = useResourceDefinitions();
  const getResourceLabel = useGetResourceLabel();
  const { permissions } = usePermissions();
  const { isMobile, setOpenMobile } = useSidebar();

  const isPM =
    permissions === "ROLE_PROJECT_MANAGER" ||
    (!permissions?.includes("ROLE_BUSINESS_HEAD") &&
      !permissions?.includes("ROLE_AUDITOR"));

  const handleClick = () => {
    if (isMobile) {
      setOpenMobile(false);
    }
  };

  return (
    <Sidebar variant="floating" collapsible="icon">
      <SidebarHeader>
        <SidebarMenu>
          <SidebarMenuItem>
            <SidebarMenuButton
              asChild
              className="data-[slot=sidebar-menu-button]:!p-1.5"
            >
              <LinkBase to="/">
                <Shell className="!size-5" />
                <span className="text-base font-semibold">Audit Management</span>
              </LinkBase>
            </SidebarMenuButton>
          </SidebarMenuItem>
        </SidebarMenu>
      </SidebarHeader>
      <SidebarContent>
        <SidebarGroup>
          <SidebarGroupContent>
            <SidebarMenu>
              {hasDashboard ? (
                <DashboardMenuItem onClick={handleClick} />
              ) : null}
              {Object.keys(resources)
                .filter((name) => {
                  const res = resources[name];
                  if (!res?.hasList) return false;
                  if (res?.options?.hideFromSidebar) return false;
                  if (name === "proformas") return false; // Rendered as sub-item under Audits
                  if (
                    isPM &&
                    HIDDEN_PM_SIDEBAR_LABELS.has(getResourceLabel(name, 2))
                  ) {
                    return false;
                  }
                  return true;
                })
                .map((name) => (
                  <ResourceMenuItem
                    key={name}
                    name={name}
                    onClick={handleClick}
                  />
                ))}
            </SidebarMenu>
          </SidebarGroupContent>
        </SidebarGroup>
      </SidebarContent>
      <SidebarFooter />
    </Sidebar>
  );
}

/**
 * Menu item for the dashboard link in the sidebar.
 *
 * This component renders a sidebar menu item that links to the dashboard page.
 * It displays as active when the user is on the dashboard route.
 *
 * @example
 * <DashboardMenuItem onClick={handleClick} />
 */
export const DashboardMenuItem = ({ onClick }: { onClick?: () => void }) => {
  const translate = useTranslate();
  const label = translate("ra.page.dashboard", {
    _: "Dashboard",
  });
  const match = useMatch({ path: "/", end: true });
  return (
    <SidebarMenuItem>
      <SidebarMenuButton asChild isActive={!!match}>
        <LinkBase to="/" onClick={onClick}>
          <House />
          {label}
        </LinkBase>
      </SidebarMenuButton>
    </SidebarMenuItem>
  );
};

/**
 * Menu item for a resource link in the sidebar.
 *
 * This component renders a sidebar menu item for a specific resource, linking to its list view.
 * It automatically fetches the resource's label and icon from the resource definitions.
 * It checks permissions and displays a skeleton placeholder while permissions are loading.
 *
 * @example
 * <ResourceMenuItem name="posts" onClick={handleClick} />
 */
export const ResourceMenuItem = ({
  name,
  onClick,
}: {
  name: string;
  onClick?: () => void;
}) => {
  const { canAccess, isPending } = useCanAccess({
    resource: name,
    action: "list",
  });
  const resources = useResourceDefinitions();
  const getResourceLabel = useGetResourceLabel();
  const { permissions } = usePermissions();
  const isBusinessHead =
    permissions === "ROLE_BUSINESS_HEAD" ||
    (typeof permissions === "string" && permissions.includes("ROLE_BUSINESS_HEAD"));
  const createPath = useCreatePath();
  const to = createPath({
    resource: name,
    type: "list",
  });
  const match = useMatch({ path: to, end: false });
  const importMatch = useMatch({ path: "/audits/import", end: true });
  const reschedulingMatch = useMatch({ path: "/audits/rescheduling", end: true });
  const rescheduledMatch = useMatch({ path: "/audits/rescheduled", end: true });
  const proformasWildcardMatch = useMatch({ path: "/proformas/*", end: false });
  const proformasExactMatch = useMatch({ path: "/proformas", end: true });

  if (isPending) {
    return <Skeleton className="h-8 w-full" />;
  }

  if (
    !resources ||
    !resources[name] ||
    !canAccess ||
    resources[name].options?.hideFromSidebar
  )
    return null;

  if (name === "audits") {
    const isProformasActive =
      !!proformasWildcardMatch || !!proformasExactMatch;
    const isReschedulingActive = !!reschedulingMatch || !!rescheduledMatch;
    const isAuditsActive =
      !!match && !importMatch && !isProformasActive && !isReschedulingActive;
    return (
      <SidebarMenuItem>
        <SidebarMenuButton asChild isActive={isAuditsActive}>
          <LinkBase to={to} state={{ _scrollToTop: true }} onClick={onClick}>
            {resources[name].icon ? (
              createElement(resources[name].icon)
            ) : (
              <List />
            )}
            {getResourceLabel(name, 2)}
          </LinkBase>
        </SidebarMenuButton>
        <SidebarMenuSub>
          <SidebarMenuSubItem>
            <SidebarMenuSubButton asChild isActive={isProformasActive}>
              <LinkBase to="/proformas" onClick={onClick}>
                <FileSpreadsheet className="!size-3.5" />
                <span>Proforma invoices</span>
              </LinkBase>
            </SidebarMenuSubButton>
          </SidebarMenuSubItem>
          {isBusinessHead && (
            <SidebarMenuSubItem>
              <SidebarMenuSubButton asChild isActive={isReschedulingActive}>
                <LinkBase to="/audits/rescheduling" onClick={onClick}>
                  <CalendarClock className="!size-3.5" />
                  <span>Rescheduling</span>
                </LinkBase>
              </SidebarMenuSubButton>
            </SidebarMenuSubItem>
          )}
          <SidebarMenuSubItem>
            <SidebarMenuSubButton asChild isActive={!!importMatch}>
              <LinkBase to="/audits/import" onClick={onClick}>
                <Upload className="!size-3.5" />
                <span>Import audits</span>
              </LinkBase>
            </SidebarMenuSubButton>
          </SidebarMenuSubItem>
        </SidebarMenuSub>
      </SidebarMenuItem>
    );
  }

  return (
    <SidebarMenuItem>
      <SidebarMenuButton asChild isActive={!!match}>
        <LinkBase to={to} state={{ _scrollToTop: true }} onClick={onClick}>
          {resources[name].icon ? (
            createElement(resources[name].icon)
          ) : (
            <List />
          )}
          {getResourceLabel(name, 2)}
        </LinkBase>
      </SidebarMenuButton>
    </SidebarMenuItem>
  );
};
