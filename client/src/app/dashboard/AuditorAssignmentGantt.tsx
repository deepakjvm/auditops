import React, { useMemo, useState } from "react";
import { useNavigate } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { useGetIdentity } from "ra-core";
import { toast } from "sonner";
import {
  format,
  addDays,
  subDays,
  isToday,
  isWeekend,
  startOfDay,
} from "date-fns";
import type { DateRange } from "react-day-picker";
import {
  CalendarRange,
  ChevronLeft,
  ChevronRight,
  Search,
  CheckCircle2,
  Clock,
  MapPin,
  User,
  Users,
  RotateCcw,
  Calendar,
  AlertCircle,
  Eye,
  Lock,
} from "lucide-react";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Badge } from "@/components/ui/badge";
import {
  Tooltip,
  TooltipContent,
  TooltipProvider,
  TooltipTrigger,
} from "@/components/ui/tooltip";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Skeleton } from "@/components/ui/skeleton";
import { apiUrl, httpClient } from "../dataProvider";
import type { GanttAssignmentItem, InternalAuditorGanttRow } from "../types";

interface AuditorAssignmentGanttProps {
  isBusinessHead: boolean;
  isOyoPm: boolean;
  isOyo?: boolean;
  pmId?: number;
  dateRange?: DateRange;
}

interface SingleGanttViewProps {
  title: string;
  subtitle: string;
  isOyo: boolean;
  badgeLabel: string;
  badgeVariant?: "default" | "secondary" | "outline" | "destructive";
  isBusinessHead?: boolean;
  pmId?: number;
  dateRange?: DateRange;
  onOpenAudit: (auditId: number, item: GanttAssignmentItem) => void;
}

type ViewSpan = 7 | 14 | 21 | 30;

const SingleGanttView: React.FC<SingleGanttViewProps> = ({
  title,
  subtitle,
  isOyo,
  badgeLabel,
  isBusinessHead = false,
  pmId,
  dateRange,
  onOpenAudit,
}) => {
  const { data: identity } = useGetIdentity();
  const [viewSpan, setViewSpan] = useState<ViewSpan>(14);
  const [searchTerm, setSearchTerm] = useState("");
  const [selectedLocation, setSelectedLocation] = useState<string>("all");
  const [statusFilter, setStatusFilter] = useState<"all" | "free-today" | "busy-today">("all");

  // Determine window start date
  const [windowStart, setWindowStart] = useState<Date>(() => {
    if (dateRange?.from) {
      return startOfDay(dateRange.from);
    }
    // Default: start 2 days before today
    return startOfDay(subDays(new Date(), 2));
  });

  // Calculate dates array for the timeline
  const dates = useMemo(() => {
    const list: Date[] = [];
    for (let i = 0; i < viewSpan; i++) {
      list.push(addDays(windowStart, i));
    }
    return list;
  }, [windowStart, viewSpan]);

  const startDateStr = format(dates[0], "yyyy-MM-dd");
  const endDateStr = format(dates[dates.length - 1], "yyyy-MM-dd");

  const queryKey = ["internalAuditorGantt", isOyo, startDateStr, endDateStr, pmId];

  const { data: rows = [], isLoading, isError, refetch } = useQuery<InternalAuditorGanttRow[]>({
    queryKey,
    queryFn: async () => {
      const params = new URLSearchParams();
      params.set("startDate", startDateStr);
      params.set("endDate", endDateStr);
      params.set("isOyo", String(isOyo));
      if (pmId) {
        params.set("pmId", String(pmId));
      }
      const res = await httpClient(`${apiUrl}/internal-auditors/gantt?${params.toString()}`);
      return res.json;
    },
    staleTime: 60_000,
  });

  // Navigation handlers
  const handlePrev = () => {
    setWindowStart((prev) => subDays(prev, Math.max(3, Math.floor(viewSpan / 2))));
  };

  const handleNext = () => {
    setWindowStart((prev) => addDays(prev, Math.max(3, Math.floor(viewSpan / 2))));
  };

  const handleToday = () => {
    setWindowStart(startOfDay(subDays(new Date(), 2)));
  };

  // Extract unique locations for filtering
  const locations = useMemo(() => {
    const set = new Set<string>();
    rows.forEach((r) => {
      if (r.location && r.location.trim()) {
        set.add(r.location.trim());
      }
    });
    return Array.from(set).sort();
  }, [rows]);

  // Today reference
  const todayStr = format(new Date(), "yyyy-MM-dd");

  // Filter auditors
  const filteredRows = useMemo(() => {
    const list = rows.filter((auditor) => {
      // Search filter
      if (searchTerm.trim()) {
        const query = searchTerm.toLowerCase();
        const matchesName = auditor.name?.toLowerCase().includes(query);
        const matchesCode = auditor.employeeCode?.toLowerCase().includes(query);
        const matchesLoc = auditor.location?.toLowerCase().includes(query);
        if (!matchesName && !matchesCode && !matchesLoc) return false;
      }

      // Location filter
      if (selectedLocation !== "all" && auditor.location !== selectedLocation) {
        return false;
      }

      // Status filter
      if (statusFilter !== "all") {
        const hasAssignmentToday = auditor.assignments?.some(
          (a) => a.scheduledDate === todayStr && a.status !== "CANCELLED"
        );
        if (statusFilter === "free-today" && hasAssignmentToday) return false;
        if (statusFilter === "busy-today" && !hasAssignmentToday) return false;
      }

      return true;
    });

    // Ensure non-PM rows appear first, and all PM rows appear at the last (both sorted by name)
    return [...list].sort((a, b) => {
      const aIsPm = Boolean(a.isProjectManager);
      const bIsPm = Boolean(b.isProjectManager);
      if (aIsPm !== bIsPm) {
        return aIsPm ? 1 : -1;
      }
      return (a.name || "").localeCompare(b.name || "");
    });
  }, [rows, searchTerm, selectedLocation, statusFilter, todayStr]);

  // Aggregate stats
  const stats = useMemo(() => {
    const totalAuditors = rows.length;
    let freeToday = 0;
    let busyToday = 0;
    let totalAssignmentsInWindow = 0;

    rows.forEach((auditor) => {
      const activeAssignments = (auditor.assignments || []).filter(
        (a) => a.status !== "CANCELLED"
      );
      totalAssignmentsInWindow += activeAssignments.length;

      const isBusyToday = activeAssignments.some((a) => a.scheduledDate === todayStr);
      if (isBusyToday) {
        busyToday++;
      } else {
        freeToday++;
      }
    });

    return { totalAuditors, freeToday, busyToday, totalAssignmentsInWindow };
  }, [rows, todayStr]);

  return (
    <Card className="border border-border/80 shadow-sm bg-card text-card-foreground">
      <CardHeader className="pb-3 border-b">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <div
              className={`p-2 rounded-lg ${
                isOyo
                  ? "bg-rose-50 text-rose-600 dark:bg-rose-950/60 dark:text-rose-400"
                  : "bg-blue-50 text-blue-600 dark:bg-blue-950/60 dark:text-blue-400"
              }`}
            >
              <CalendarRange className="size-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <CardTitle className="text-lg font-semibold tracking-tight">
                  {title}
                </CardTitle>
                <Badge
                  variant={isOyo ? "destructive" : "secondary"}
                  className="text-xs font-medium"
                >
                  {badgeLabel}
                </Badge>
              </div>
              <p className="text-xs text-muted-foreground mt-0.5">{subtitle}</p>
            </div>
          </div>

          {/* Quick Metrics Bar */}
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <div className="flex items-center gap-1.5 px-2.5 py-1 rounded-md bg-muted/60 border">
              <Users className="size-3.5 text-muted-foreground" />
              <span className="text-muted-foreground">Auditors:</span>
              <span className="font-semibold">{stats.totalAuditors}</span>
            </div>
            <div className="flex items-center gap-1.5 px-2.5 py-1 rounded-md bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-800/50 text-emerald-700 dark:text-emerald-400">
              <CheckCircle2 className="size-3.5" />
              <span>Free Today:</span>
              <span className="font-semibold">{stats.freeToday}</span>
            </div>
            <div className="flex items-center gap-1.5 px-2.5 py-1 rounded-md bg-amber-50 dark:bg-amber-950/40 border border-amber-200 dark:border-amber-800/50 text-amber-700 dark:text-amber-400">
              <Clock className="size-3.5" />
              <span>Assigned Today:</span>
              <span className="font-semibold">{stats.busyToday}</span>
            </div>
          </div>
        </div>

        {/* Toolbar: Navigation, Span & Filters */}
        <div className="flex flex-col sm:flex-row flex-wrap items-stretch sm:items-center justify-between gap-2.5 pt-3 mt-1 border-t">
          {/* Navigation Controls */}
          <div className="flex items-center gap-1.5">
            <Button
              variant="outline"
              size="sm"
              onClick={handlePrev}
              className="h-8 px-2"
              title="Previous"
            >
              <ChevronLeft className="size-4" />
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={handleToday}
              className="h-8 text-xs font-medium px-2.5"
            >
              Today
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={handleNext}
              className="h-8 px-2"
              title="Next"
            >
              <ChevronRight className="size-4" />
            </Button>
            <div className="text-xs font-semibold px-2 py-1 rounded bg-muted/50 border ml-1">
              {format(dates[0], "MMM d")} – {format(dates[dates.length - 1], "MMM d, yyyy")}
            </div>

            {/* View Span selector */}
            <div className="flex items-center gap-1 ml-2">
              {([7, 14, 21, 30] as ViewSpan[]).map((span) => (
                <Button
                  key={span}
                  variant={viewSpan === span ? "default" : "ghost"}
                  size="sm"
                  onClick={() => setViewSpan(span)}
                  className="h-7 text-xs px-2"
                >
                  {span}d
                </Button>
              ))}
            </div>
          </div>

          {/* Search & Dropdown Filters */}
          <div className="flex flex-wrap items-center gap-2">
            <div className="relative w-44">
              <Search className="absolute left-2.5 top-2 size-3.5 text-muted-foreground" />
              <Input
                placeholder="Search auditor..."
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                className="h-8 pl-8 text-xs"
              />
            </div>

            {locations.length > 0 && (
              <Select value={selectedLocation} onValueChange={setSelectedLocation}>
                <SelectTrigger className="h-8 text-xs w-32">
                  <SelectValue placeholder="Location" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">All Locations</SelectItem>
                  {locations.map((loc) => (
                    <SelectItem key={loc} value={loc}>
                      {loc}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            )}

            <Select
              value={statusFilter}
              onValueChange={(val: "all" | "free-today" | "busy-today") => setStatusFilter(val)}
            >
              <SelectTrigger className="h-8 text-xs w-32">
                <SelectValue placeholder="Availability" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="all">All Status</SelectItem>
                <SelectItem value="free-today">Free Today</SelectItem>
                <SelectItem value="busy-today">Assigned Today</SelectItem>
              </SelectContent>
            </Select>

            {(searchTerm || selectedLocation !== "all" || statusFilter !== "all") && (
              <Button
                variant="ghost"
                size="sm"
                onClick={() => {
                  setSearchTerm("");
                  setSelectedLocation("all");
                  setStatusFilter("all");
                }}
                className="h-8 px-2 text-xs text-muted-foreground hover:text-foreground"
                title="Reset filters"
              >
                <RotateCcw className="size-3.5" />
              </Button>
            )}
          </div>
        </div>
      </CardHeader>

      <CardContent className="p-0">
        {/* Loading / Error States */}
        {isLoading && (
          <div className="p-6 space-y-3">
            <div className="flex items-center gap-2">
              <Skeleton className="h-6 w-48" />
              <Skeleton className="h-6 w-24" />
            </div>
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-12 w-full" />
            <Skeleton className="h-12 w-full" />
            <Skeleton className="h-12 w-full" />
          </div>
        )}

        {isError && (
          <div className="p-8 text-center space-y-3">
            <AlertCircle className="size-8 mx-auto text-destructive" />
            <div className="text-sm font-medium">Failed to load auditor schedule</div>
            <Button variant="outline" size="sm" onClick={() => refetch()}>
              Try again
            </Button>
          </div>
        )}

        {!isLoading && !isError && filteredRows.length === 0 && (
          <div className="p-12 text-center text-muted-foreground space-y-2">
            <User className="size-8 mx-auto text-muted-foreground/60" />
            <div className="text-sm font-medium">No internal auditors found</div>
            <p className="text-xs">
              {rows.length === 0
                ? "No internal auditors configured for this pool."
                : "No internal auditors match your current filters."}
            </p>
            {rows.length > 0 && (
              <Button
                variant="outline"
                size="sm"
                onClick={() => {
                  setSearchTerm("");
                  setSelectedLocation("all");
                  setStatusFilter("all");
                }}
                className="text-xs mt-2"
              >
                Reset filters
              </Button>
            )}
          </div>
        )}

        {/* Timeline Grid */}
        {!isLoading && !isError && filteredRows.length > 0 && (
          <TooltipProvider delayDuration={150}>
            <div className="overflow-x-auto">
              <table className="w-full border-collapse text-left text-xs">
                <thead>
                  <tr className="border-b bg-muted/40 divide-x divide-border/60">
                    {/* Fixed Auditor Column Header */}
                    <th className="sticky left-0 z-20 bg-muted/90 backdrop-blur min-w-[200px] max-w-[240px] px-3 py-2.5 font-semibold text-muted-foreground shadow-sm">
                      <div className="flex items-center justify-between">
                        <span>Auditor ({filteredRows.length})</span>
                        <span className="text-[10px] text-muted-foreground/80 font-normal">
                          Emp ID / City
                        </span>
                      </div>
                    </th>

                    {/* Date Column Headers */}
                    {dates.map((date) => {
                      const dateIso = format(date, "yyyy-MM-dd");
                      const isCurrentDay = isToday(date);
                      const isSatSun = isWeekend(date);

                      return (
                        <th
                          key={dateIso}
                          className={`min-w-[105px] max-w-[125px] px-2 py-2 text-center font-medium transition-colors ${
                            isCurrentDay
                              ? "bg-primary/10 text-primary font-bold shadow-inner"
                              : isSatSun
                              ? "bg-muted/60 text-muted-foreground"
                              : "text-muted-foreground"
                          }`}
                        >
                          <div className="flex flex-col items-center">
                            <span className="text-[10px] uppercase tracking-wider">
                              {format(date, "EEE")}
                            </span>
                            <div className="flex items-center gap-1 mt-0.5">
                              <span
                                className={`text-xs px-1.5 py-0.5 rounded-full ${
                                  isCurrentDay
                                    ? "bg-primary text-primary-foreground font-bold"
                                    : ""
                                }`}
                              >
                                {format(date, "d")}
                              </span>
                              <span className="text-[10px] opacity-75">
                                {format(date, "MMM")}
                              </span>
                            </div>
                          </div>
                        </th>
                      );
                    })}
                  </tr>
                </thead>

                <tbody className="divide-y divide-border/60">
                  {filteredRows.map((auditor) => {
                    // Group assignments by scheduled date
                    const assignmentsByDate = new Map<string, GanttAssignmentItem[]>();
                    (auditor.assignments || []).forEach((item: GanttAssignmentItem) => {
                      if (!item.scheduledDate) return;
                      const list = assignmentsByDate.get(item.scheduledDate) || [];
                      list.push(item);
                      assignmentsByDate.set(item.scheduledDate, list);
                    });

                    const totalAssignedInRange = dates.reduce((acc, d) => {
                      const iso = format(d, "yyyy-MM-dd");
                      const items = (assignmentsByDate.get(iso) || []).filter(
                        (a) => a.status !== "CANCELLED"
                      );
                      return acc + items.length;
                    }, 0);

                    return (
                      <tr
                        key={auditor.id}
                        className="hover:bg-muted/30 transition-colors divide-x divide-border/60"
                      >
                        {/* Fixed Auditor Column */}
                        <td className="sticky left-0 z-10 bg-card/95 backdrop-blur px-3 py-2 shadow-sm min-w-[200px] max-w-[240px]">
                          <div className="flex flex-col gap-0.5">
                            <div className="flex items-center justify-between gap-1">
                              <div className="flex items-center gap-1.5 truncate max-w-[155px]">
                                <span className="font-semibold text-foreground truncate" title={auditor.name}>
                                  {auditor.name}
                                </span>
                                {auditor.isProjectManager && (
                                  <Badge
                                    variant="outline"
                                    className="h-4 px-1 text-[9px] font-semibold border-amber-500/40 text-amber-600 bg-amber-50/50 dark:bg-amber-950/20 shrink-0"
                                    title="Project Manager"
                                  >
                                    PM
                                  </Badge>
                                )}
                              </div>
                              {totalAssignedInRange > 0 && (
                                <Badge
                                  variant="secondary"
                                  className="h-4 px-1.5 text-[10px] font-normal shrink-0"
                                  title={`${totalAssignedInRange} audits in view`}
                                >
                                  {totalAssignedInRange}
                                </Badge>
                              )}
                            </div>

                            <div className="flex items-center gap-2 text-[11px] text-muted-foreground">
                              {auditor.employeeCode && (
                                <span className="font-mono text-[10px] text-muted-foreground/80">
                                  {auditor.employeeCode}
                                </span>
                              )}
                              {auditor.location && (
                                <div className="flex items-center gap-0.5 truncate text-[10px]">
                                  <MapPin className="size-2.5 shrink-0 opacity-70" />
                                  <span className="truncate">{auditor.location}</span>
                                </div>
                              )}
                            </div>
                          </div>
                        </td>

                        {/* Date Cells */}
                        {dates.map((date) => {
                          const dateIso = format(date, "yyyy-MM-dd");
                          const isCurrentDay = isToday(date);
                          const isSatSun = isWeekend(date);
                          const itemsForDay = assignmentsByDate.get(dateIso) || [];
                          const activeItems = itemsForDay.filter((a) => a.status !== "CANCELLED");

                          // Cell background styling
                          const cellBg = isCurrentDay
                            ? "bg-primary/5"
                            : isSatSun
                            ? "bg-muted/20"
                            : "";

                          if (activeItems.length === 0) {
                            return (
                              <td
                                key={dateIso}
                                className={`p-1.5 text-center align-middle group min-w-[105px] max-w-[125px] ${cellBg}`}
                              >
                                <div className="h-full min-h-[38px] flex items-center justify-center rounded transition-colors group-hover:bg-emerald-500/10">
                                  <Tooltip>
                                    <TooltipTrigger asChild>
                                      <div className="flex items-center gap-1 text-[11px] text-emerald-600/70 dark:text-emerald-400/70 font-medium px-2 py-0.5 rounded cursor-default select-none">
                                        <span className="size-1.5 rounded-full bg-emerald-500" />
                                        <span>Free</span>
                                      </div>
                                    </TooltipTrigger>
                                    <TooltipContent
                                      side="top"
                                      hideArrow
                                      sideOffset={6}
                                      className="bg-popover text-popover-foreground border border-border shadow-md text-xs p-2.5 rounded-lg z-50"
                                    >
                                      <div className="font-bold text-foreground text-xs">{auditor.name} is Free</div>
                                      <div className="text-muted-foreground text-[11px] mt-0.5">
                                        Available on {format(date, "EEEE, MMM d, yyyy")}
                                      </div>
                                      {auditor.location && (
                                        <div className="text-muted-foreground text-[11px] mt-0.5">
                                          Base Location: {auditor.location}
                                        </div>
                                      )}
                                    </TooltipContent>
                                  </Tooltip>
                                </div>
                              </td>
                            );
                          }

                          // When auditor has one or more assignments on this date
                          return (
                            <td
                              key={dateIso}
                              className={`p-1 align-top min-w-[105px] max-w-[125px] ${cellBg}`}
                            >
                              <div className="flex flex-col gap-1 min-h-[38px]">
                                {activeItems.map((item) => {
                                  // Color scheme based on audit status
                                  const status = (item.status || "").toUpperCase();
                                  let badgeStyle =
                                    "bg-amber-100 text-amber-900 border-amber-300 dark:bg-amber-950/60 dark:text-amber-200 dark:border-amber-800";

                                  if (status === "COMPLETED") {
                                    badgeStyle =
                                      "bg-emerald-100 text-emerald-900 border-emerald-300 dark:bg-emerald-950/60 dark:text-emerald-200 dark:border-emerald-800";
                                  } else if (status === "RUNNING") {
                                    badgeStyle =
                                      "bg-blue-100 text-blue-900 border-blue-300 dark:bg-blue-950/60 dark:text-blue-200 dark:border-blue-800";
                                  } else if (status === "IN_REVIEW") {
                                    badgeStyle =
                                      "bg-purple-100 text-purple-900 border-purple-300 dark:bg-purple-950/60 dark:text-purple-200 dark:border-purple-800";
                                  }

                                  const displayName =
                                    item.hotelName ||
                                    item.partyName ||
                                    item.partyCode ||
                                    item.brandName ||
                                    `Audit #${item.auditId}`;

                                  const isControlled =
                                    isBusinessHead ||
                                    item.canViewAudit === true ||
                                    (item.canViewAudit === undefined &&
                                      (!item.pmEmail ||
                                        (identity?.email &&
                                          item.pmEmail.toLowerCase() === identity.email.toLowerCase())));

                                  return (
                                    <Tooltip key={item.auditId}>
                                      <TooltipTrigger asChild>
                                        <button
                                          type="button"
                                          onClick={() => {
                                            if (!isControlled) {
                                              toast.info("This audit is managed by another project manager.");
                                              return;
                                            }
                                            onOpenAudit(item.auditId, item);
                                          }}
                                          className={`w-full text-left p-1 rounded border shadow-xs transition-all ${
                                            isControlled
                                              ? "hover:scale-[1.02] hover:shadow-sm cursor-pointer"
                                              : "opacity-85 cursor-not-allowed"
                                          } ${badgeStyle}`}
                                        >
                                          <div className="flex items-center justify-between gap-1">
                                            <span className="font-semibold truncate text-[11px] leading-tight">
                                              {displayName}
                                            </span>
                                            <span className="text-[9px] font-mono shrink-0 opacity-80">
                                              #{item.auditId}
                                            </span>
                                          </div>
                                          <div className="flex items-center justify-between gap-1 mt-0.5 text-[9px] opacity-80">
                                            <span className="truncate">
                                              {item.shift ? item.shift.toUpperCase() : "DAY"}
                                            </span>
                                            {item.mandays && item.mandays > 1 && (
                                              <span className="font-semibold">
                                                {item.mandays}md
                                              </span>
                                            )}
                                          </div>
                                        </button>
                                      </TooltipTrigger>
                                      <TooltipContent
                                        side="top"
                                        hideArrow
                                        sideOffset={6}
                                        className="bg-popover text-popover-foreground border border-border shadow-xl text-xs max-w-xs p-3.5 space-y-2 rounded-lg z-50 pointer-events-none"
                                      >
                                        <div className="flex items-center justify-between gap-2 border-b border-border pb-1.5">
                                          <span className="font-bold text-foreground text-xs">
                                            Audit #{item.auditId}
                                          </span>
                                          <Badge
                                            variant="outline"
                                            className="text-[10px] py-0 font-medium border-border bg-muted/60 text-foreground"
                                          >
                                            {item.status || "SCHEDULED"}
                                          </Badge>
                                        </div>

                                        <div className="space-y-1.5 text-[11px]">
                                          {item.clientName && (
                                            <div className="flex items-baseline justify-between gap-3">
                                              <span className="text-muted-foreground font-medium shrink-0">Client:</span>
                                              <span className="font-semibold text-foreground text-right">{item.clientName}</span>
                                            </div>
                                          )}
                                          {item.brandName && (
                                            <div className="flex items-baseline justify-between gap-3">
                                              <span className="text-muted-foreground font-medium shrink-0">Brand:</span>
                                              <span className="font-semibold text-foreground text-right">{item.brandName}</span>
                                            </div>
                                          )}
                                          {(item.hotelName || item.partyName) && (
                                            <div className="flex items-baseline justify-between gap-3">
                                              <span className="text-muted-foreground font-medium shrink-0">
                                                {item.isOyo ? "Hotel" : "Store"}:
                                              </span>
                                              <span className="font-semibold text-foreground text-right">
                                                {item.hotelName || item.partyName}
                                              </span>
                                            </div>
                                          )}
                                          {item.pmName && (
                                            <div className="flex items-baseline justify-between gap-3">
                                              <span className="text-muted-foreground font-medium shrink-0">Project Manager:</span>
                                              <span className="font-semibold text-foreground text-right">{item.pmName}</span>
                                            </div>
                                          )}
                                          {item.cityName && (
                                            <div className="flex items-baseline justify-between gap-3">
                                              <span className="text-muted-foreground font-medium shrink-0">City:</span>
                                              <span className="font-semibold text-foreground text-right">{item.cityName}</span>
                                            </div>
                                          )}
                                          <div className="flex items-baseline justify-between gap-3">
                                            <span className="text-muted-foreground font-medium shrink-0">Shift:</span>
                                            <span className="font-semibold text-foreground text-right">
                                              {item.shift ? item.shift.toUpperCase() : "DAY"}{" "}
                                              {item.timeFrom && item.timeTo
                                                ? `(${item.timeFrom} - ${item.timeTo})`
                                                : ""}
                                            </span>
                                          </div>
                                          {item.mandays && (
                                            <div className="flex items-baseline justify-between gap-3">
                                              <span className="text-muted-foreground font-medium shrink-0">Mandays:</span>
                                              <span className="font-semibold text-foreground text-right">
                                                {item.mandays}
                                              </span>
                                            </div>
                                          )}
                                        </div>

                                        {isControlled ? (
                                          <div className="pt-1.5 border-t border-border text-[10px] text-primary flex items-center gap-1 font-semibold">
                                            <Eye className="size-3" />
                                            Click to view audit details
                                          </div>
                                        ) : (
                                          <div className="pt-1.5 border-t border-border text-[10px] text-muted-foreground flex items-center gap-1 font-medium">
                                            <Lock className="size-3 shrink-0" />
                                            <span>
                                              Not accessible {item.pmName ? `(Managed by ${item.pmName})` : "(Managed by another PM)"}
                                            </span>
                                          </div>
                                        )}
                                      </TooltipContent>
                                    </Tooltip>
                                  );
                                })}
                              </div>
                            </td>
                          );
                        })}
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </TooltipProvider>
        )}
      </CardContent>
    </Card>
  );
};

export const AuditorAssignmentGantt: React.FC<AuditorAssignmentGanttProps> = ({
  isBusinessHead,
  isOyoPm,
  isOyo: isOyoProp,
  pmId,
  dateRange,
}) => {
  const navigate = useNavigate();
  const [activeTab, setActiveTab] = useState<"both" | "retail" | "oyo">("both");

  const handleOpenAudit = (auditId: number, item?: GanttAssignmentItem) => {
    if (!isBusinessHead && item && item.canViewAudit === false) {
      toast.info("This audit is managed by another project manager.");
      return;
    }
    navigate(`/audits?id=${auditId}`);
  };

  // If explicit isOyo prop is given, render that specific pool's timeline directly
  if (isOyoProp !== undefined) {
    return (
      <div className="space-y-4">
        <SingleGanttView
          title={isOyoProp ? "Oyo Internal Auditor Schedule" : "Retail Internal Auditor Schedule"}
          subtitle={
            isOyoProp
              ? "Assignments and availability of internal auditors for Oyo audits."
              : "Assignments and availability of internal auditors for Retail brands."
          }
          isOyo={isOyoProp}
          badgeLabel={isOyoProp ? "Oyo Pool" : "Retail Pool"}
          badgeVariant={isOyoProp ? "destructive" : "secondary"}
          isBusinessHead={isBusinessHead}
          pmId={pmId}
          dateRange={dateRange}
          onOpenAudit={handleOpenAudit}
        />
      </div>
    );
  }

  return (
    <div className="space-y-4">
      {/* If Business Head: render view selector tabs and both charts */}
      {isBusinessHead ? (
        <div className="space-y-4">
          <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 bg-muted/30 p-2.5 rounded-lg border">
            <div className="flex items-center gap-2">
              <Calendar className="size-5 text-primary" />
              <div>
                <h3 className="text-sm font-semibold text-foreground">
                  Internal Auditor Assignment Timelines
                </h3>
                <p className="text-xs text-muted-foreground">
                  Gantt charts to check auditor availability for scheduling audits.
                </p>
              </div>
            </div>

            <Tabs
              value={activeTab}
              onValueChange={(val: string) => setActiveTab(val as "both" | "retail" | "oyo")}
              className="w-auto"
            >
              <TabsList className="h-8">
                <TabsTrigger value="both" className="text-xs px-3">
                  Both Charts
                </TabsTrigger>
                <TabsTrigger value="retail" className="text-xs px-3">
                  Retail Only
                </TabsTrigger>
                <TabsTrigger value="oyo" className="text-xs px-3">
                  Oyo Only
                </TabsTrigger>
              </TabsList>
            </Tabs>
          </div>

          {(activeTab === "both" || activeTab === "retail") && (
            <SingleGanttView
              title="Retail Internal Auditor Schedule"
              subtitle="Assignments and availability of internal auditors for Retail brands."
              isOyo={false}
              badgeLabel="Retail Auditors"
              badgeVariant="secondary"
              isBusinessHead={true}
              pmId={pmId}
              dateRange={dateRange}
              onOpenAudit={handleOpenAudit}
            />
          )}

          {(activeTab === "both" || activeTab === "oyo") && (
            <SingleGanttView
              title="Oyo Internal Auditor Schedule"
              subtitle="Assignments and availability of internal auditors for Oyo audits."
              isOyo={true}
              badgeLabel="Oyo Auditors"
              badgeVariant="destructive"
              isBusinessHead={true}
              pmId={pmId}
              dateRange={dateRange}
              onOpenAudit={handleOpenAudit}
            />
          )}
        </div>
      ) : (
        /* If PM: Show the relevant chart based on isOyoPm */
        <SingleGanttView
          title={isOyoPm ? "Oyo Internal Auditor Schedule" : "Retail Internal Auditor Schedule"}
          subtitle={
            isOyoPm
              ? "Assignments and availability of internal auditors for Oyo audits."
              : "Assignments and availability of internal auditors for Retail brands."
          }
          isOyo={isOyoPm}
          badgeLabel={isOyoPm ? "Oyo Pool" : "Retail Pool"}
          badgeVariant={isOyoPm ? "destructive" : "secondary"}
          isBusinessHead={false}
          pmId={pmId}
          dateRange={dateRange}
          onOpenAudit={handleOpenAudit}
        />
      )}
    </div>
  );
};

export default AuditorAssignmentGantt;
