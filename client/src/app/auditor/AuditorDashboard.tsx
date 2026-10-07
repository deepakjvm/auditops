import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { apiUrl, httpClient } from "../dataProvider";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Link } from "react-router";
import { Breadcrumb } from "@/components/admin";
import { Translate } from "ra-core";
import { AuditExecutionModal } from "./AuditExecutionModal";
import { CardWithIcon } from "../dashboard/CardWithIcon";
import { addDays, format } from "date-fns";
import {
  AlertCircle,
  Briefcase,
  Calendar,
  CalendarClock,
  CheckCircle2,
  ClipboardCheck,
  ClipboardPenLine,
  Clock,
  Mail,
  MapPin,
  Phone,
  ReceiptText,
  Search,
  ShieldCheck,
  Store,
  User,
  Users,
} from "lucide-react";

export const AuditorDashboard = () => {
  const [searchQuery, setSearchQuery] = useState<string>("" );
  const [activeAuditForExecution, setActiveAuditForExecution] = useState<any | null>(null);

  // Fetch auditor profile & stats
  const profileQry = useQuery({
    queryKey: ["auditorProfile"],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/auditor/profile`);
      return json;
    },
  });

  // Fetch only today's audits for this auditor
  const auditsQry = useQuery({
    queryKey: ["auditorAudits", "today", searchQuery],
    queryFn: async () => {
      const filterObj: Record<string, string> = { status: "today" };
      if (searchQuery.trim()) {
        filterObj.q = searchQuery.trim();
      }
      const filterParam = encodeURIComponent(JSON.stringify(filterObj));
      const rangeParam = encodeURIComponent(JSON.stringify([0, 99]));
      const { json } = await httpClient(
        `${apiUrl}/auditor/audits?filter=${filterParam}&range=${rangeParam}&sort=%5B%22scheduledDate%22%2C%22ASC%22%5D`
      );
      return json;
    },
  });

  const profile = profileQry.data;
  const stats = profile?.stats;
  const audits: any[] = auditsQry.data || [];

  const handleAuditCompleted = () => {
    profileQry.refetch();
    auditsQry.refetch();
  };

  const formatCurrency = (amount?: number) => {
    if (amount === undefined || amount === null) return "₹0";
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: "INR",
      maximumFractionDigits: 0,
    }).format(amount);
  };

  const today = new Date();
  const todayStr = format(today, "yyyy-MM-dd");
  const next7Days = addDays(today, 7);

  const next7DaysFilterParam = encodeURIComponent(
    JSON.stringify({
      scheduledDateRange: {
        from: todayStr,
        to: format(next7Days, "yyyy-MM-dd"),
      },
    })
  );

  return (
    <>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>
            <Translate i18nKey="ra.page.dashboard">Home</Translate>
          </Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <div className="p-4 md:p-6 space-y-6 max-w-7xl mx-auto">
      {/* Profile Welcome Banner */}
      <div className="rounded-xl border bg-card p-4 sm:p-5 shadow-xs">
        <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
          <div className="space-y-1">
            <div className="flex flex-wrap items-center gap-2 sm:gap-2.5">
              <h1 className="text-xl sm:text-2xl font-bold tracking-tight">
                {profile?.name ? `Welcome back, ${profile.name}` : "Auditor Portal"}
              </h1>
              {profile?.auditorType === "EMPLOYEE" ? (
                <Badge className="bg-sky-100 text-sky-800 dark:bg-sky-950/60 dark:text-sky-300 border-sky-300 gap-1">
                  <ShieldCheck className="h-3 w-3" />
                  Internal Auditor (Employee)
                </Badge>
              ) : (
                <Badge className="bg-purple-100 text-purple-800 dark:bg-purple-950/60 dark:text-purple-300 border-purple-300 gap-1">
                  <Briefcase className="h-3 w-3" />
                  Vendor: {profile?.vendorName || "Partner"}
                </Badge>
              )}
            </div>
            <p className="text-sm text-muted-foreground flex items-center gap-3 flex-wrap">
              {profile?.email && (
                <span className="flex items-center gap-1">
                  <Mail className="h-3.5 w-3.5" />
                  {profile.email}
                </span>
              )}
              {profile?.phoneNum && (
                <span className="flex items-center gap-1">
                  <Phone className="h-3.5 w-3.5" />
                  {profile.phoneNum}
                </span>
              )}
            </p>
          </div>
        </div>
      </div>

      {/* KPI Metric Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-5 gap-4 mb-4">
        <CardWithIcon
          to="/auditor/upcoming"
          icon={CalendarClock}
          title="Assigned"
          subtitle={stats?.assignedCount ?? 0}
          iconBgClass="bg-indigo-100 dark:bg-indigo-950/60"
          iconColorClass="text-indigo-600 dark:text-indigo-400"
          borderAccentClass="hover:border-indigo-400 dark:hover:border-indigo-600 border-t-2 border-t-indigo-500"
        />
        <CardWithIcon
          to="/auditor/due"
          icon={Clock}
          title="Due audits"
          subtitle={stats?.dueCount ?? stats?.todayCount ?? 0}
          iconBgClass="bg-amber-100 dark:bg-amber-950/60"
          iconColorClass="text-amber-600 dark:text-amber-400"
          borderAccentClass="hover:border-amber-400 dark:hover:border-amber-600 border-t-2 border-t-amber-500"
        />
        <CardWithIcon
          to={`/auditor/upcoming?tab=overview&filter=${next7DaysFilterParam}`}
          icon={ClipboardPenLine}
          title="Next 7 days"
          subtitle={stats?.next7DaysCount ?? 0}
          iconBgClass="bg-teal-100 dark:bg-teal-950/60"
          iconColorClass="text-teal-600 dark:text-teal-400"
          borderAccentClass="hover:border-teal-400 dark:hover:border-teal-600 border-t-2 border-t-teal-500"
        />
        <CardWithIcon
          to="/auditor/billing"
          icon={ReceiptText}
          title="Billing"
          subtitle={stats?.billingCount ?? 0}
          iconBgClass="bg-purple-100 dark:bg-purple-950/60"
          iconColorClass="text-purple-600 dark:text-purple-400"
          borderAccentClass="hover:border-purple-400 dark:hover:border-purple-600 border-t-2 border-t-purple-500"
        />
        <CardWithIcon
          to="/auditor/completed"
          icon={CheckCircle2}
          title="Completed audits"
          subtitle={stats?.completedCount ?? 0}
          iconBgClass="bg-emerald-100 dark:bg-emerald-950/60"
          iconColorClass="text-emerald-600 dark:text-emerald-400"
          borderAccentClass="hover:border-emerald-400 dark:hover:border-emerald-600 border-t-2 border-t-emerald-500"
        />
      </div>

      {/* Today's Audits Section Header & Search */}
      <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-3">
        <div>
          <h2 className="text-lg font-semibold tracking-tight flex items-center gap-2">
            <Clock className="h-5 w-5 text-amber-600" />
            Today's Audits
            {audits.length > 0 && (
              <Badge variant="secondary" className="text-xs font-mono">
                {audits.length}
              </Badge>
            )}
          </h2>
          <p className="text-xs text-muted-foreground">
            Audits scheduled for today
          </p>
        </div>

        <div className="flex items-center gap-2 w-full sm:w-auto">
          <div className="relative w-full sm:w-72">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              placeholder="Search today's audits..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="pl-8 text-xs"
            />
          </div>
        </div>
      </div>

      {/* Audits Grid */}
      {auditsQry.isLoading ? (
        <div className="p-12 text-center text-muted-foreground text-sm">
          Loading today's scheduled audits...
        </div>
      ) : audits.length === 0 ? (
        <Card className="p-10 text-center space-y-3">
          <div className="mx-auto w-10 h-10 rounded-full bg-muted flex items-center justify-center">
            <ClipboardCheck className="h-5 w-5 text-muted-foreground" />
          </div>
          <div className="space-y-1">
            <h3 className="font-semibold text-base">
              {searchQuery ? "No matching audits found" : "No audits scheduled for today"}
            </h3>
            <p className="text-xs text-muted-foreground max-w-sm mx-auto">
              {searchQuery
                ? `No audits matching "${searchQuery}" scheduled for today.`
                : "You have no audits scheduled for today. Check your upcoming audits schedule for future assignments."}
            </p>
          </div>
          {!searchQuery && (
            <div className="pt-2 flex justify-center gap-2">
              <Button size="sm" asChild variant="default" className="text-xs">
                <Link to="/auditor/upcoming">View Upcoming Audits</Link>
              </Button>
              <Button size="sm" asChild variant="outline" className="text-xs">
                <Link to="/auditor/due">View Due Audits</Link>
              </Button>
              <Button size="sm" asChild variant="outline" className="text-xs">
                <Link to="/auditor/billing">View Billing</Link>
              </Button>
            </div>
          )}
        </Card>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {audits.map((audit) => {
            const isCompleted = !!audit.completed;
            const isMissed = audit.status === "MISSED";
            const isToday = audit.scheduledDate === todayStr || audit.status === "TODAY";

            return (
              <Card
                key={audit.id}
                className={`flex flex-col transition-shadow hover:shadow-md ${
                  isCompleted
                    ? "border-emerald-200 dark:border-emerald-900"
                    : "border-amber-400 dark:border-amber-600 shadow-xs"
                }`}
              >
                <CardHeader className="p-4 pb-2 space-y-1.5">
                  <div className="flex justify-between items-start gap-2">
                    <div className="space-y-0.5 min-w-0">
                      <CardTitle className="text-base font-semibold truncate flex items-center gap-1.5">
                        <Store className="h-4 w-4 text-primary shrink-0" />
                        <span className="truncate">{audit.store?.name}</span>
                      </CardTitle>
                      <CardDescription className="text-xs font-mono">
                        Code: {audit.store?.code}
                      </CardDescription>
                    </div>

                    {isCompleted ? (
                      <Badge
                        variant="outline"
                        className="bg-emerald-50 text-emerald-700 border-emerald-300 dark:bg-emerald-950/40 dark:text-emerald-400 gap-1 text-[11px] shrink-0"
                      >
                        <CheckCircle2 className="h-3 w-3" />
                        Completed
                      </Badge>
                    ) : isMissed ? (
                      <Badge
                        variant="outline"
                        className="bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950/40 dark:text-rose-400 gap-1 text-[11px] shrink-0"
                      >
                        <AlertCircle className="h-3 w-3" />
                        Missed
                      </Badge>
                    ) : (
                      <Badge
                        variant="outline"
                        className="bg-amber-50 text-amber-700 border-amber-300 dark:bg-amber-950/40 dark:text-amber-400 gap-1 text-[11px] shrink-0 animate-pulse"
                      >
                        <Clock className="h-3 w-3" />
                        Due Today
                      </Badge>
                    )}
                  </div>

                  <div className="flex flex-wrap gap-1.5 pt-1">
                    <Badge variant="secondary" className="text-[10px]">
                      {audit.store?.brand?.client?.name || "Client"}
                    </Badge>
                    <Badge variant="outline" className="text-[10px]">
                      {audit.store?.brand?.name || "Brand"}
                    </Badge>
                    {audit.store?.shift && (
                      <Badge variant="outline" className="text-[10px] text-muted-foreground">
                        {audit.store.shift.replace("_", " ")}
                      </Badge>
                    )}
                  </div>
                </CardHeader>

                <CardContent className="p-4 pt-2 space-y-3 flex-1 flex flex-col justify-between text-xs">
                  <div className="space-y-2">
                    {/* Address & City */}
                    <div className="flex items-start gap-1.5 text-muted-foreground">
                      <MapPin className="h-3.5 w-3.5 shrink-0 mt-0.5 text-primary" />
                      <span className="line-clamp-2">
                        {audit.store?.address},{" "}
                        {audit.store?.city?.name || "City"}
                      </span>
                    </div>

                    {/* Schedule Date */}
                    <div className="flex items-center justify-between text-muted-foreground pt-1 border-t border-muted">
                      <span className="flex items-center gap-1">
                        <Calendar className="h-3.5 w-3.5" />
                        Scheduled:
                      </span>
                      <span className="font-semibold text-foreground">
                        {audit.scheduledDate || "Unscheduled"}
                      </span>
                    </div>

                    {/* Integrated Project Manager Section */}
                    {audit.projectManager && (
                      <div className="bg-muted/40 p-2 rounded border flex items-center justify-between">
                        <div className="flex items-center gap-1.5">
                          <User className="h-3.5 w-3.5 text-muted-foreground" />
                          <div>
                            <span className="text-[10px] text-muted-foreground block leading-none">
                              Project Manager
                            </span>
                            <span className="font-medium text-foreground text-xs">
                              {audit.projectManager.name}
                            </span>
                          </div>
                        </div>
                        {audit.projectManager.email && (
                          <a
                            href={`mailto:${audit.projectManager.email}?subject=Audit Query for Store ${audit.store?.name} (${audit.store?.code})`}
                            className="text-primary hover:underline flex items-center gap-0.5 text-[11px]"
                            title="Contact Project Manager"
                          >
                            <Mail className="h-3 w-3" />
                            Email PM
                          </a>
                        )}
                      </div>
                    )}

                    {/* Co-auditors info */}
                    {audit.coAuditors && audit.coAuditors.length > 1 && (
                      <div className="flex items-center gap-1.5 text-muted-foreground text-[11px]">
                        <Users className="h-3.5 w-3.5" />
                        <span>
                          Team: {audit.coAuditors.length} auditors assigned
                        </span>
                      </div>
                    )}

                    {/* If Completed - Show Counts */}
                    {isCompleted && (
                      <div className="bg-emerald-50/70 dark:bg-emerald-950/30 p-2.5 rounded border border-emerald-200 dark:border-emerald-800 space-y-1 text-xs">
                        <div className="flex justify-between">
                          <span className="text-muted-foreground">Counted Qty:</span>
                          <span className="font-bold text-emerald-700 dark:text-emerald-400">
                            {audit.completed?.stockQty?.toLocaleString("en-IN") ||
                              audit.stockQty?.toLocaleString("en-IN") ||
                              0}{" "}
                            units
                          </span>
                        </div>
                        <div className="flex justify-between">
                          <span className="text-muted-foreground">Counted Value:</span>
                          <span className="font-bold text-emerald-700 dark:text-emerald-400">
                            {formatCurrency(
                              audit.completed?.stockValue || audit.stockValue
                            )}
                          </span>
                        </div>
                        {audit.completed?.date && (
                          <div className="flex justify-between text-[11px] text-muted-foreground">
                            <span>Completed on:</span>
                            <span>{audit.completed.date}</span>
                          </div>
                        )}
                        {audit.completed?.notes && (
                          <div className="text-[11px] text-muted-foreground pt-1 border-t border-emerald-200/60 dark:border-emerald-800/60 italic">
                            "{audit.completed.notes}"
                          </div>
                        )}
                      </div>
                    )}
                  </div>

                  {/* Card Action Button */}
                  <div className="pt-2">
                    {isCompleted ? (
                      <Button
                        variant="outline"
                        size="sm"
                        className="w-full text-xs"
                        onClick={() => setActiveAuditForExecution(audit)}
                      >
                        Update / Edit results
                      </Button>
                    ) : isToday ? (
                      <Button
                        size="sm"
                        className="w-full text-xs cursor-pointer gap-1.5 bg-emerald-600 hover:bg-emerald-700 text-white"
                        onClick={() => setActiveAuditForExecution(audit)}
                      >
                        <CheckCircle2 className="h-3.5 w-3.5" />
                        Submit results
                      </Button>
                    ) : null}
                  </div>
                </CardContent>
              </Card>
            );
          })}
        </div>
      )}

      {/* Audit Execution Modal */}
      {activeAuditForExecution && (
        <AuditExecutionModal
          audit={activeAuditForExecution}
          isOpen={!!activeAuditForExecution}
          onClose={() => setActiveAuditForExecution(null)}
          onCompleted={handleAuditCompleted}
        />
      )}
    </div>
    </>
  );
};
