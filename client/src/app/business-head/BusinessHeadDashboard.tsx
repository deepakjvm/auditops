import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { useGetIdentity } from "ra-core";
import { Breadcrumb } from "@/components/admin";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { Card, CardContent } from "@/components/ui/card";
import {
  RotateCcw,
  ShieldCheck,
  Building,
  Users,
  MapPin,
  FileText,
  UserCheck,
} from "lucide-react";
import { format, subDays, startOfDay } from "date-fns";
import type { DateRange } from "react-day-picker";
import { Link } from "react-router";

import { apiUrl, httpClient } from "../dataProvider";
import { BusinessHeadDashboardData } from "./types";
import { BusinessHeadKpiCards } from "./BusinessHeadKpiCards";
import { PmPortfolioSection } from "./PmPortfolioSection";
import { AuditLifecycleChart } from "./AuditLifecycleChart";
import { PmComparisonChart } from "./PmComparisonChart";
import { EcosystemSection } from "./EcosystemSection";
import DateRangeFilter from "../dashboard/DateRangeFilter";

export const BusinessHeadDashboard = () => {
  const { data: identity } = useGetIdentity();
  const [dateRange, setDateRange] = useState<DateRange | undefined>(undefined);
  const [activePreset, setActivePreset] = useState<"all" | "today" | "7d" | "30d">("all");

  const fromStr = dateRange?.from ? format(dateRange.from, "yyyy-MM-dd") : undefined;
  const toStr = dateRange?.to
    ? format(dateRange.to, "yyyy-MM-dd")
    : dateRange?.from
    ? format(dateRange.from, "yyyy-MM-dd")
    : undefined;

  const queryParams = new URLSearchParams();
  if (fromStr) queryParams.set("from", fromStr);
  if (toStr) queryParams.set("to", toStr);
  const queryString = queryParams.toString() ? `?${queryParams.toString()}` : "";

  const {
    data,
    isLoading,
    isError,
    refetch,
    isFetching,
  } = useQuery<BusinessHeadDashboardData>({
    queryKey: ["businessHeadDashboard", fromStr, toStr],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/business-head/dashboard${queryString}`);
      return json;
    },
    staleTime: 60 * 1000,
  });

  const handlePreset = (preset: "all" | "today" | "7d" | "30d") => {
    setActivePreset(preset);
    const today = startOfDay(new Date());

    if (preset === "all") {
      setDateRange(undefined);
    } else if (preset === "today") {
      setDateRange({ from: today, to: today });
    } else if (preset === "7d") {
      setDateRange({ from: subDays(today, 7), to: today });
    } else if (preset === "30d") {
      setDateRange({ from: subDays(today, 30), to: today });
    }
  };

  return (
    <div className="flex flex-col gap-6 p-4 md:p-6 max-w-[1600px] mx-auto w-full">
      {/* Breadcrumb Navigation */}
      <Breadcrumb />

      {/* Header Banner */}
      <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4 pb-2 border-b border-border/60">
        <div>
          <div className="flex items-center gap-2">
            <span className="p-1.5 rounded-lg bg-primary/10 text-primary">
              <ShieldCheck className="size-5" />
            </span>
            <h1 className="text-2xl font-bold tracking-tight text-foreground">
              Business Head Executive Dashboard
            </h1>
          </div>
          <p className="text-xs md:text-sm text-muted-foreground mt-1">
            Welcome{identity?.fullName ? `, ${identity.fullName}` : ""}. Real-time macro oversight across all audits, project managers, and field workforce.
          </p>
        </div>

        {/* Filters and Controls */}
        <div className="flex flex-wrap items-center gap-2">
          {/* Preset Buttons */}
          <div className="flex items-center bg-muted/60 p-0.5 rounded-lg border border-border/50">
            <Button
              variant={activePreset === "all" && !dateRange ? "default" : "ghost"}
              size="sm"
              onClick={() => handlePreset("all")}
              className="h-8 px-2.5 text-xs"
            >
              All Time
            </Button>
            <Button
              variant={activePreset === "today" ? "default" : "ghost"}
              size="sm"
              onClick={() => handlePreset("today")}
              className="h-8 px-2.5 text-xs"
            >
              Today
            </Button>
            <Button
              variant={activePreset === "7d" ? "default" : "ghost"}
              size="sm"
              onClick={() => handlePreset("7d")}
              className="h-8 px-2.5 text-xs"
            >
              7 Days
            </Button>
            <Button
              variant={activePreset === "30d" ? "default" : "ghost"}
              size="sm"
              onClick={() => handlePreset("30d")}
              className="h-8 px-2.5 text-xs"
            >
              30 Days
            </Button>
          </div>

          {/* Date Picker Popover */}
          <DateRangeFilter
            dateRange={dateRange}
            setDateRange={(range) => {
              setActivePreset("all");
              setDateRange(range);
            }}
            label=""
          />

          {/* Refresh Button */}
          <Button
            variant="outline"
            size="sm"
            onClick={() => refetch()}
            disabled={isFetching}
            className="h-9 px-3 gap-1.5 text-xs"
            title="Refresh dashboard metrics"
          >
            <RotateCcw className={`size-3.5 ${isFetching ? "animate-spin" : ""}`} />
            <span className="hidden sm:inline">Refresh</span>
          </Button>
        </div>
      </div>

      {/* Main Content State */}
      {isLoading ? (
        <div className="space-y-6">
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
            {[1, 2, 3, 4].map((i) => (
              <Skeleton key={i} className="h-44 rounded-xl" />
            ))}
          </div>
          <Skeleton className="h-96 rounded-xl" />
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            <Skeleton className="h-80 rounded-xl" />
            <Skeleton className="h-80 rounded-xl" />
          </div>
        </div>
      ) : isError || !data ? (
        <Card className="border-destructive/40 bg-destructive/5 text-center p-8">
          <CardContent className="space-y-3">
            <h3 className="text-base font-semibold text-destructive">Failed to load dashboard metrics</h3>
            <p className="text-xs text-muted-foreground">
              An error occurred while aggregating data for the Business Head Dashboard.
            </p>
            <Button variant="outline" size="sm" onClick={() => refetch()}>
              Try Again
            </Button>
          </CardContent>
        </Card>
      ) : (
        <div className="space-y-6">
          {/* 1. Top Bento KPI Cards */}
          <BusinessHeadKpiCards data={data} />

          {/* 2. Project Managers & Audit Command Center */}
          <PmPortfolioSection projectManagers={data.projectManagers} />

          {/* 3. Visualizations Row */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            <AuditLifecycleChart audits={data.audits} />
            <PmComparisonChart projectManagers={data.projectManagers} />
          </div>

          {/* 4. Top Clients & Geographic Footprint */}
          <EcosystemSection
            topClients={data.topClients}
            cityDistribution={data.cityDistribution}
          />

          {/* 5. Quick Resource Management Navigator */}
          <Card className="border-border/60 bg-muted/20">
            <CardContent className="p-4 flex flex-col md:flex-row items-center justify-between gap-4">
              <div className="text-center md:text-left">
                <span className="text-xs font-semibold uppercase tracking-wider text-muted-foreground block">
                  Operations & Resource Registry
                </span>
                <span className="text-xs text-muted-foreground">
                  Quick access to view and manage company entities and personnel
                </span>
              </div>
              <div className="flex flex-wrap items-center justify-center gap-2">
                <Button variant="outline" size="sm" asChild className="h-8 text-xs gap-1.5">
                  <Link to="/internal-auditors">
                    <UserCheck className="size-3.5 text-blue-500" />
                    Internal Auditors
                  </Link>
                </Button>
                <Button variant="outline" size="sm" asChild className="h-8 text-xs gap-1.5">
                  <Link to="/freelancers">
                    <Users className="size-3.5 text-indigo-500" />
                    Freelancers
                  </Link>
                </Button>
                <Button variant="outline" size="sm" asChild className="h-8 text-xs gap-1.5">
                  <Link to="/vendors">
                    <Building className="size-3.5 text-amber-500" />
                    Vendors
                  </Link>
                </Button>
                <Button variant="outline" size="sm" asChild className="h-8 text-xs gap-1.5">
                  <Link to="/clients">
                    <Building className="size-3.5 text-emerald-500" />
                    Clients
                  </Link>
                </Button>
                <Button variant="outline" size="sm" asChild className="h-8 text-xs gap-1.5">
                  <Link to="/cities">
                    <MapPin className="size-3.5 text-rose-500" />
                    Cities
                  </Link>
                </Button>
                <Button variant="outline" size="sm" asChild className="h-8 text-xs gap-1.5">
                  <Link to="/proformas">
                    <FileText className="size-3.5 text-violet-500" />
                    Proformas
                  </Link>
                </Button>
              </div>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
};

export default BusinessHeadDashboard;
