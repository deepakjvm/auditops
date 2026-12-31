import { Link, useLocation } from "react-router";
import { useGetIdentity, usePermissions } from "ra-core";
import {
  Sidebar,
  SidebarContent,
  SidebarFooter,
  SidebarGroup,
  SidebarGroupContent,
  SidebarGroupLabel,
  SidebarHeader,
  SidebarMenu,
  SidebarMenuButton,
  SidebarMenuItem,
  SidebarMenuSub,
  SidebarMenuSubButton,
  SidebarMenuSubItem,
  SidebarRail,
  useSidebar,
} from "@/components/ui/sidebar";
import { Avatar, AvatarFallback, AvatarImage } from "@/components/ui/avatar";
import {
  Briefcase,
  Building2,
  CalendarClock,
  CalendarRange,
  CircleCheck,
  ClipboardCheck,
  Clock,
  FileCheck,
  FileClock,
  FileEdit,
  FileSpreadsheet,
  History,
  House,
  Receipt,
  ReceiptText,
  ShieldCheck,
  Store,
  Upload,
  UserCheck,
  Users,
  UserX,
} from "lucide-react";

/**
 * Standard Shadcn UI navigation sidebar.
 *
 * Provides organized, role-aware navigation for Business Heads, Project Managers,
 * and Field Auditors with collapsible icon-only mode and mobile drawer support.
 */
export function AppSidebar() {
  const { permissions } = usePermissions();
  const { data: identity } = useGetIdentity();
  const { isMobile, setOpenMobile } = useSidebar();
  const location = useLocation();
  const pathname = location.pathname;

  const isBusinessHead =
    permissions === "ROLE_BUSINESS_HEAD" ||
    (typeof permissions === "string" && permissions.includes("ROLE_BUSINESS_HEAD"));
  const isAuditor =
    permissions === "ROLE_AUDITOR" ||
    (typeof permissions === "string" && permissions.includes("ROLE_AUDITOR"));
  const isOyoPM = Boolean(identity?.isOyo);

  const roleLabel = isBusinessHead
    ? "Business Head"
    : isAuditor
      ? "Internal auditor"
      : "Project Manager";

  const handleClick = () => {
    if (isMobile) {
      setOpenMobile(false);
    }
  };

  const initials = identity?.fullName
    ? identity.fullName
        .split(" ")
        .map((n: string) => n[0])
        .filter(Boolean)
        .slice(0, 2)
        .join("")
        .toUpperCase()
    : (identity?.email?.[0] || "U").toUpperCase();

  // Active route matching
  const isDashboardActive = isAuditor
    ? pathname === "/auditor/dashboard"
    : pathname === "/" || pathname === "";
  const isImportActive = pathname === "/audits/import";
  const isUpdateActive = pathname === "/audits/update";
  const isChangesAfterCompletionActive =
    pathname.startsWith("/audits/changes-after-schedule");
  const isRescheduledActive = pathname.startsWith("/audits/rescheduled");
  const isClientBillingActive = pathname.startsWith("/client-billing");
  const isOyoAuditsActive =
    pathname.startsWith("/oyo-audits") ||
    (pathname.startsWith("/audits") && new URLSearchParams(location.search).get("isOyo") === "true");
  const isAuditsActive =
    pathname.startsWith("/audits") &&
    !isImportActive &&
    !isUpdateActive &&
    !isChangesAfterCompletionActive &&
    !isRescheduledActive &&
    !isClientBillingActive &&
    !isOyoAuditsActive;
  const isProformasActive = pathname.startsWith("/proformas");
  const isAuditorScheduleActive = pathname.startsWith(
    "/auditors-schedule"
  );
  const isBillingActive =
    pathname.startsWith("/billing") || pathname.startsWith("/audits/billing");

  // Masters
  const isProjectManagersActive = pathname.startsWith("/project-managers");
  const isInternalAuditorsActive =
    pathname.startsWith("/internal-auditors") && !isAuditorScheduleActive;
  const isVendorsActive = pathname.startsWith("/vendors");
  const isFreelancersActive = pathname.startsWith("/freelancers");
  const isClientsActive = pathname.startsWith("/clients");
  const isCitiesActive = pathname.startsWith("/cities");

  // Auditor routes
  const isRunningActive = pathname.startsWith("/auditor/running");
  const isUpcomingActive = pathname.startsWith("/auditor/upcoming");
  const isAuditorInReviewBillingActive = pathname.startsWith(
    "/auditor/in-review-billing"
  );
  const isAuditorCompletedBillingActive = pathname.startsWith(
    "/auditor/completed-billing"
  );
  const isInReviewActive =
    pathname.startsWith("/auditor/in-review") && !isAuditorInReviewBillingActive;
  const isCompletedActive =
    pathname.startsWith("/auditor/completed") && !isAuditorCompletedBillingActive;
  const isAuditorBillingActive = pathname.startsWith("/auditor/billing");
  const isAssignmentRemovedActive =
    pathname.startsWith("/auditor/assignment-removed");

  return (
    <Sidebar variant="floating" collapsible="icon">
      {/* Brand Header */}
      <SidebarHeader className="border-b border-sidebar-border px-3 py-2.5">
        <SidebarMenu>
          <SidebarMenuItem>
            <SidebarMenuButton
              size="lg"
              asChild
              className="hover:bg-sidebar-accent/50 transition-colors"
            >
              <Link to={isAuditor ? "/auditor/running" : "/"} onClick={handleClick}>
                <div className="flex aspect-square size-8 items-center justify-center rounded-lg bg-primary text-primary-foreground shadow-sm">
                  <ShieldCheck className="size-4" />
                </div>
                <div className="flex flex-col gap-0.5 leading-none">
                  <span className="font-semibold text-sm tracking-tight text-foreground">
                    AuditOps
                  </span>
                  <span className="text-[11px] text-muted-foreground font-medium">
                    {roleLabel}
                  </span>
                </div>
              </Link>
            </SidebarMenuButton>
          </SidebarMenuItem>
        </SidebarMenu>
      </SidebarHeader>

      {/* Navigation Content */}
      <SidebarContent className="px-2 py-2">
        {isAuditor ? (
          /* ================= Auditor Navigation ================= */
          <>
            <SidebarGroup>
              <SidebarGroupContent>
                <SidebarMenu>
                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isDashboardActive}
                      tooltip="Dashboard"
                    >
                      <Link to="/auditor/dashboard" state={{ _scrollToTop: true }} onClick={handleClick}>
                        <House />
                        <span>Dashboard</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>
                </SidebarMenu>
              </SidebarGroupContent>
            </SidebarGroup>

            <SidebarGroup>
              <SidebarGroupLabel>Audit Execution</SidebarGroupLabel>
              <SidebarGroupContent>
                <SidebarMenu>
                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isUpcomingActive}
                      tooltip="Upcoming audits"
                    >
                      <Link
                        to="/auditor/upcoming"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <CalendarClock />
                        <span>Upcoming audits</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isRunningActive}
                      tooltip="Running audits"
                    >
                      <Link
                        to="/auditor/running"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <Clock />
                        <span>Running audits</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isInReviewActive}
                      tooltip="In-review audits"
                    >
                      <Link
                        to="/auditor/in-review"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <ClipboardCheck />
                        <span>In-review audits</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isCompletedActive}
                      tooltip="Completed audits"
                    >
                      <Link
                        to="/auditor/completed"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <CircleCheck />
                        <span>Completed audits</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isAssignmentRemovedActive}
                      tooltip="Assignment removed"
                    >
                      <Link
                        to="/auditor/assignment-removed"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <UserX />
                        <span>Assignment removed</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>
                </SidebarMenu>
              </SidebarGroupContent>
            </SidebarGroup>

            <SidebarGroup>
              <SidebarGroupLabel>Billing</SidebarGroupLabel>
              <SidebarGroupContent>
                <SidebarMenu>
                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isAuditorBillingActive}
                      tooltip="Billing"
                    >
                      <Link
                        to="/auditor/billing"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <ReceiptText />
                        <span>Billing</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isAuditorInReviewBillingActive}
                      tooltip="In-review billing"
                    >
                      <Link
                        to="/auditor/in-review-billing"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <FileClock />
                        <span>In-review billing</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isAuditorCompletedBillingActive}
                      tooltip="Completed billing"
                    >
                      <Link
                        to="/auditor/completed-billing"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <FileCheck />
                        <span>Completed billing</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>
                </SidebarMenu>
              </SidebarGroupContent>
            </SidebarGroup>
          </>
        ) : (
          /* ================= PM & Business Head Navigation ================= */
          <>
            <SidebarGroup>
              <SidebarGroupContent>
                <SidebarMenu>
                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isDashboardActive}
                      tooltip="Dashboard"
                    >
                      <Link to="/" state={{ _scrollToTop: true }} onClick={handleClick}>
                        <House />
                        <span>Dashboard</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>
                </SidebarMenu>
              </SidebarGroupContent>
            </SidebarGroup>

            <SidebarGroup>
              <SidebarGroupLabel>Operations</SidebarGroupLabel>
              <SidebarGroupContent>
                <SidebarMenu>
                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isAuditsActive}
                      tooltip={isBusinessHead ? "Retail Audits" : "Audits"}
                    >
                      <Link
                        to="/audits"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <ClipboardCheck />
                        <span>{isBusinessHead ? "Retail Audits" : "Audits"}</span>
                      </Link>
                    </SidebarMenuButton>

                    <SidebarMenuSub>
                      {isBusinessHead && (
                        <>
                          <SidebarMenuSubItem>
                            <SidebarMenuSubButton
                              asChild
                              isActive={isRescheduledActive}
                              tooltip="Rescheduled"
                            >
                              <Link
                                to="/audits/rescheduled"
                                state={{ _scrollToTop: true }}
                                onClick={handleClick}
                              >
                                <CalendarClock className="!size-3.5" />
                                <span>Rescheduled</span>
                              </Link>
                            </SidebarMenuSubButton>
                          </SidebarMenuSubItem>

                          <SidebarMenuSubItem>
                            <SidebarMenuSubButton
                              asChild
                              isActive={isChangesAfterCompletionActive}
                              tooltip="Change after scheduled"
                            >
                              <Link
                                to="/audits/changes-after-schedule"
                                state={{ _scrollToTop: true }}
                                onClick={handleClick}
                              >
                                <History className="!size-3.5" />
                                <span>Change after scheduled</span>
                              </Link>
                            </SidebarMenuSubButton>
                          </SidebarMenuSubItem>
                        </>
                      )}
                      {!isBusinessHead && (
                        <>
                          <SidebarMenuSubItem>
                            <SidebarMenuSubButton
                              asChild
                              isActive={isImportActive}
                              tooltip="Import audits"
                            >
                              <Link
                                to="/audits/import"
                                state={{ _scrollToTop: true }}
                                onClick={handleClick}
                              >
                                <Upload className="!size-3.5" />
                                <span>Import audits</span>
                              </Link>
                            </SidebarMenuSubButton>
                          </SidebarMenuSubItem>

                          <SidebarMenuSubItem>
                            <SidebarMenuSubButton
                              asChild
                              isActive={isUpdateActive}
                              tooltip="Bulk update"
                            >
                              <Link
                                to="/audits/update"
                                state={{ _scrollToTop: true }}
                                onClick={handleClick}
                              >
                                <FileEdit className="!size-3.5" />
                                <span>Bulk update</span>
                              </Link>
                            </SidebarMenuSubButton>
                          </SidebarMenuSubItem>
                        </>
                      )}
                    </SidebarMenuSub>
                  </SidebarMenuItem>

                  {isBusinessHead && (
                    <SidebarMenuItem>
                      <SidebarMenuButton
                        asChild
                        isActive={isOyoAuditsActive}
                        tooltip="Oyo Audits"
                      >
                        <Link
                          to="/oyo-audits"
                          state={{ _scrollToTop: true }}
                          onClick={handleClick}
                        >
                          <Building2 />
                          <span>Oyo Audits</span>
                        </Link>
                      </SidebarMenuButton>
                    </SidebarMenuItem>
                  )}

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isProformasActive}
                      tooltip="Proforma Invoices"
                    >
                      <Link
                        to="/proformas"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <FileSpreadsheet />
                        <span>Proforma Invoices</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  {!isOyoPM && (
                    <SidebarMenuItem>
                      <SidebarMenuButton
                        asChild
                        isActive={isClientBillingActive}
                        tooltip="Client billing"
                      >
                        <Link
                          to="/client-billing"
                          state={{ _scrollToTop: true }}
                          onClick={handleClick}
                        >
                          <ReceiptText />
                          <span>Client billing</span>
                        </Link>
                      </SidebarMenuButton>
                    </SidebarMenuItem>
                  )}

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isAuditorScheduleActive}
                      tooltip="Internal auditors schedule"
                    >
                      <Link
                        to="/auditors-schedule"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <CalendarRange />
                        <span>Internal auditors schedule</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isBillingActive}
                      tooltip="Billing"
                    >
                      <Link
                        to="/billing"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <Receipt />
                        <span>Billing</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>
                </SidebarMenu>
              </SidebarGroupContent>
            </SidebarGroup>

            <SidebarGroup>
              <SidebarGroupLabel>
                {isBusinessHead ? "Directory & Management" : "Directory & Masters"}
              </SidebarGroupLabel>
              <SidebarGroupContent>
                <SidebarMenu>
                  {isBusinessHead && (
                    <SidebarMenuItem>
                      <SidebarMenuButton
                        asChild
                        isActive={isProjectManagersActive}
                        tooltip="Project Managers"
                      >
                        <Link
                          to="/project-managers"
                          state={{ _scrollToTop: true }}
                          onClick={handleClick}
                        >
                          <Briefcase />
                          <span>Project Managers</span>
                        </Link>
                      </SidebarMenuButton>
                    </SidebarMenuItem>
                  )}

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isInternalAuditorsActive}
                      tooltip="Internal Auditors"
                    >
                      <Link
                        to="/internal-auditors"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <Users />
                        <span>Internal Auditors</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isVendorsActive}
                      tooltip="Vendors"
                    >
                      <Link
                        to="/vendors"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <Store />
                        <span>Vendors</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isFreelancersActive}
                      tooltip="Freelancers"
                    >
                      <Link
                        to="/freelancers"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <UserCheck />
                        <span>Freelancers</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>

                  {!isOyoPM && (
                    <SidebarMenuItem>
                      <SidebarMenuButton
                        asChild
                        isActive={isClientsActive}
                        tooltip="Clients"
                      >
                        <Link
                          to="/clients"
                          state={{ _scrollToTop: true }}
                          onClick={handleClick}
                        >
                          <Briefcase />
                          <span>Clients</span>
                        </Link>
                      </SidebarMenuButton>
                    </SidebarMenuItem>
                  )}

                  <SidebarMenuItem>
                    <SidebarMenuButton
                      asChild
                      isActive={isCitiesActive}
                      tooltip="Cities"
                    >
                      <Link
                        to="/cities"
                        state={{ _scrollToTop: true }}
                        onClick={handleClick}
                      >
                        <Building2 />
                        <span>Cities</span>
                      </Link>
                    </SidebarMenuButton>
                  </SidebarMenuItem>
                </SidebarMenu>
              </SidebarGroupContent>
            </SidebarGroup>
          </>
        )}
      </SidebarContent>

      {/* User Footer Profile */}
      <SidebarFooter className="border-t border-sidebar-border p-2">
        <SidebarMenu>
          <SidebarMenuItem>
            <SidebarMenuButton
              size="lg"
              className="hover:bg-sidebar-accent/60 transition-colors cursor-default"
              tooltip={identity?.fullName || "User Profile"}
            >
              <Avatar className="h-8 w-8 rounded-lg border border-sidebar-border">
                <AvatarImage src={identity?.avatar} alt={identity?.fullName} />
                <AvatarFallback className="rounded-lg bg-primary/10 text-primary text-xs font-semibold">
                  {initials}
                </AvatarFallback>
              </Avatar>
              <div className="grid flex-1 text-left text-sm leading-tight min-w-0">
                <span className="truncate font-semibold text-xs text-foreground">
                  {identity?.fullName || identity?.email || "User"}
                </span>
                <span className="truncate text-[10px] text-muted-foreground">
                  {identity?.email || roleLabel}
                </span>
              </div>
            </SidebarMenuButton>
          </SidebarMenuItem>
        </SidebarMenu>
      </SidebarFooter>

      <SidebarRail />
    </Sidebar>
  );
}
