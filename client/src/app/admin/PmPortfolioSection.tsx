import * as React from "react";
import { useState } from "react";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Avatar, AvatarFallback, AvatarImage } from "@/components/ui/avatar";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogDescription,
} from "@/components/ui/dialog";
import {
  Search,
  LayoutGrid,
  Table as TableIcon,
  IndianRupee,
  Layers,
  CheckCircle2,
  Clock,
  AlertCircle,
  ExternalLink,
  Briefcase,
  Flame,
  Check,
} from "lucide-react";
import { PmWorkload } from "./types";
import { formatCurrency, formatNumber } from "./utils";
import { Link } from "react-router";

interface PmPortfolioSectionProps {
  projectManagers: PmWorkload[];
}

export const PmPortfolioSection: React.FC<PmPortfolioSectionProps> = ({ projectManagers }) => {
  const [searchTerm, setSearchTerm] = useState("");
  const [viewMode, setViewMode] = useState<"grid" | "table">("grid");
  const [filterType, setFilterType] = useState<"all" | "heavy" | "high_completion" | "has_pending">("all");
  const [selectedPm, setSelectedPm] = useState<PmWorkload | null>(null);

  const filteredPms = projectManagers.filter((pm) => {
    const matchesSearch =
      pm.name.toLowerCase().includes(searchTerm.toLowerCase()) ||
      pm.email.toLowerCase().includes(searchTerm.toLowerCase());

    if (!matchesSearch) return false;

    if (filterType === "heavy") {
      return pm.activeAudits >= 15;
    }
    if (filterType === "high_completion") {
      return pm.completionRate >= 80;
    }
    if (filterType === "has_pending") {
      return pm.pendingAudits > 0;
    }
    return true;
  });

  const getInitials = (name: string) => {
    return name
      .split(" ")
      .map((n) => n[0])
      .join("")
      .toUpperCase()
      .slice(0, 2);
  };

  return (
    <Card className="border-border/60 shadow-xs">
      <CardHeader className="pb-4">
        <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
          <div>
            <div className="flex items-center gap-2">
              <div className="p-1.5 rounded-lg bg-primary/10 text-primary">
                <Briefcase className="size-5" />
              </div>
              <CardTitle className="text-xl font-bold">Project Managers & Audit Portfolio</CardTitle>
            </div>
            <CardDescription className="mt-1 text-sm text-muted-foreground">
              Executive tracking of project managers, active audit workload, execution velocity, and proforma revenue
            </CardDescription>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <div className="relative w-64">
              <Search className="absolute left-2.5 top-2.5 size-4 text-muted-foreground" />
              <Input
                placeholder="Search PM by name or email..."
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                className="pl-8 h-9 text-xs"
              />
            </div>

            <div className="flex items-center bg-muted/60 p-0.5 rounded-lg border border-border/50">
              <Button
                variant={viewMode === "grid" ? "default" : "ghost"}
                size="sm"
                onClick={() => setViewMode("grid")}
                className="h-8 px-2.5 text-xs gap-1.5"
              >
                <LayoutGrid className="size-3.5" />
                Cards
              </Button>
              <Button
                variant={viewMode === "table" ? "default" : "ghost"}
                size="sm"
                onClick={() => setViewMode("table")}
                className="h-8 px-2.5 text-xs gap-1.5"
              >
                <TableIcon className="size-3.5" />
                Table
              </Button>
            </div>
          </div>
        </div>

        {/* Filter Pills */}
        <div className="flex flex-wrap gap-1.5 pt-3">
          <Button
            variant={filterType === "all" ? "secondary" : "outline"}
            size="sm"
            onClick={() => setFilterType("all")}
            className="h-7 text-xs px-2.5 rounded-full"
          >
            All PMs ({projectManagers.length})
          </Button>
          <Button
            variant={filterType === "heavy" ? "secondary" : "outline"}
            size="sm"
            onClick={() => setFilterType("heavy")}
            className="h-7 text-xs px-2.5 rounded-full gap-1"
          >
            <Flame className="size-3 text-orange-500" />
            Heavy Workload ({projectManagers.filter((p) => p.activeAudits >= 15).length})
          </Button>
          <Button
            variant={filterType === "high_completion" ? "secondary" : "outline"}
            size="sm"
            onClick={() => setFilterType("high_completion")}
            className="h-7 text-xs px-2.5 rounded-full gap-1"
          >
            <Check className="size-3 text-emerald-500" />
            High Completion &gt;80% ({projectManagers.filter((p) => p.completionRate >= 80).length})
          </Button>
          <Button
            variant={filterType === "has_pending" ? "secondary" : "outline"}
            size="sm"
            onClick={() => setFilterType("has_pending")}
            className="h-7 text-xs px-2.5 rounded-full gap-1"
          >
            <AlertCircle className="size-3 text-amber-500" />
            Has Pending ({projectManagers.filter((p) => p.pendingAudits > 0).length})
          </Button>
        </div>
      </CardHeader>

      <CardContent>
        {filteredPms.length === 0 ? (
          <div className="py-12 text-center text-muted-foreground text-sm">
            No project managers matching your criteria.
          </div>
        ) : viewMode === "grid" ? (
          <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
            {filteredPms.map((pm) => {
              const isHeavy = pm.activeAudits >= 15;
              const isHighCompletion = pm.completionRate >= 80;

              return (
                <div
                  key={pm.id}
                  onClick={() => setSelectedPm(pm)}
                  className="group relative rounded-xl border border-border/70 bg-card p-4.5 hover:border-primary/50 hover:shadow-md transition-all duration-200 cursor-pointer flex flex-col justify-between"
                >
                  <div>
                    {/* Header: PM Info & Badges */}
                    <div className="flex items-start justify-between gap-3">
                      <div className="flex items-center gap-3">
                        <Avatar className="size-11 border-2 border-primary/20 group-hover:border-primary/50 transition-colors">
                          {pm.avatar && <AvatarImage src={pm.avatar} alt={pm.name} />}
                          <AvatarFallback className="bg-primary/10 text-primary font-semibold text-xs">
                            {getInitials(pm.name)}
                          </AvatarFallback>
                        </Avatar>
                        <div>
                          <h4 className="font-semibold text-sm text-foreground group-hover:text-primary transition-colors flex items-center gap-1.5">
                            {pm.name}
                          </h4>
                          <p className="text-xs text-muted-foreground truncate max-w-[170px]">
                            {pm.email}
                          </p>
                        </div>
                      </div>

                      <div className="flex flex-col items-end gap-1">
                        {isHeavy ? (
                          <Badge variant="secondary" className="bg-orange-50 text-orange-700 dark:bg-orange-950/60 dark:text-orange-400 text-[10px] font-medium px-1.5 py-0">
                            High Load
                          </Badge>
                        ) : isHighCompletion ? (
                          <Badge variant="secondary" className="bg-emerald-50 text-emerald-700 dark:bg-emerald-950/60 dark:text-emerald-400 text-[10px] font-medium px-1.5 py-0">
                            On Track
                          </Badge>
                        ) : (
                          <Badge variant="outline" className="text-[10px] font-medium px-1.5 py-0">
                            Balanced
                          </Badge>
                        )}
                        <span className="text-[11px] text-muted-foreground">
                          {formatNumber(pm.totalAudits)} Audits
                        </span>
                      </div>
                    </div>

                    {/* Completion Rate & Progress Bar */}
                    <div className="mt-4 space-y-1.5">
                      <div className="flex items-center justify-between text-xs">
                        <span className="font-medium text-muted-foreground">Completion Velocity</span>
                        <span className="font-bold text-foreground">{pm.completionRate}%</span>
                      </div>
                      <div className="h-2 w-full rounded-full bg-muted overflow-hidden">
                        <div
                          className={`h-full transition-all duration-500 rounded-full ${
                            pm.completionRate >= 80
                              ? "bg-emerald-500"
                              : pm.completionRate >= 50
                              ? "bg-blue-500"
                              : "bg-amber-500"
                          }`}
                          style={{ width: `${Math.min(pm.completionRate, 100)}%` }}
                        />
                      </div>
                    </div>

                    {/* Audit Status Pills */}
                    <div className="grid grid-cols-4 gap-1.5 mt-3.5 text-center text-[11px]">
                      <div className="bg-emerald-50/70 dark:bg-emerald-950/30 text-emerald-700 dark:text-emerald-400 rounded-lg p-1.5">
                        <span className="block font-bold">{pm.completedAudits}</span>
                        <span className="text-[10px] opacity-80">Completed</span>
                      </div>
                      <div className="bg-indigo-50/70 dark:bg-indigo-950/30 text-indigo-700 dark:text-indigo-400 rounded-lg p-1.5">
                        <span className="block font-bold">{pm.activeAudits}</span>
                        <span className="text-[10px] opacity-80">Active</span>
                      </div>
                      <div className="bg-sky-50/70 dark:bg-sky-950/30 text-sky-700 dark:text-sky-400 rounded-lg p-1.5">
                        <span className="block font-bold">{pm.scheduledAudits}</span>
                        <span className="text-[10px] opacity-80">Scheduled</span>
                      </div>
                      <div className="bg-amber-50/70 dark:bg-amber-950/30 text-amber-700 dark:text-amber-400 rounded-lg p-1.5">
                        <span className="block font-bold">{pm.pendingAudits}</span>
                        <span className="text-[10px] opacity-80">Pending</span>
                      </div>
                    </div>
                  </div>

                  {/* Financial Footer */}
                  <div className="mt-4 pt-3 border-t border-border/50 flex items-center justify-between text-xs">
                    <div className="flex items-center gap-1.5 text-muted-foreground">
                      <IndianRupee className="size-3.5 text-primary" />
                      <span className="font-semibold text-foreground">
                        {formatCurrency(pm.totalAmount)}
                      </span>
                    </div>
                    <span className="text-[11px] text-muted-foreground">
                      {pm.proformaCount} Proformas
                    </span>
                  </div>
                </div>
              );
            })}
          </div>
        ) : (
          /* Table View */
          <div className="rounded-lg border border-border/60 overflow-hidden">
            <div className="overflow-x-auto">
              <table className="w-full text-xs text-left">
                <thead className="bg-muted/50 text-muted-foreground font-semibold border-b border-border/60">
                  <tr>
                    <th className="p-3">Project Manager</th>
                    <th className="p-3 text-right">Total Audits</th>
                    <th className="p-3 text-right">Completed</th>
                    <th className="p-3 text-right">Active</th>
                    <th className="p-3 text-right">Scheduled</th>
                    <th className="p-3 text-right">Pending</th>
                    <th className="p-3 text-center">Completion %</th>
                    <th className="p-3 text-right">Proformas</th>
                    <th className="p-3 text-right">Revenue</th>
                    <th className="p-3 text-center">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border/40">
                  {filteredPms.map((pm) => (
                    <tr
                      key={pm.id}
                      className="hover:bg-muted/30 transition-colors cursor-pointer"
                      onClick={() => setSelectedPm(pm)}
                    >
                      <td className="p-3">
                        <div className="flex items-center gap-2.5">
                          <Avatar className="size-7">
                            {pm.avatar && <AvatarImage src={pm.avatar} />}
                            <AvatarFallback className="text-[10px]">
                              {getInitials(pm.name)}
                            </AvatarFallback>
                          </Avatar>
                          <div>
                            <div className="font-semibold text-foreground">{pm.name}</div>
                            <div className="text-[11px] text-muted-foreground">{pm.email}</div>
                          </div>
                        </div>
                      </td>
                      <td className="p-3 text-right font-bold text-foreground">
                        {formatNumber(pm.totalAudits)}
                      </td>
                      <td className="p-3 text-right font-medium text-emerald-600 dark:text-emerald-400">
                        {formatNumber(pm.completedAudits)}
                      </td>
                      <td className="p-3 text-right font-medium text-indigo-600 dark:text-indigo-400">
                        {formatNumber(pm.activeAudits)}
                      </td>
                      <td className="p-3 text-right font-medium text-sky-600 dark:text-sky-400">
                        {formatNumber(pm.scheduledAudits)}
                      </td>
                      <td className="p-3 text-right font-medium text-amber-600 dark:text-amber-400">
                        {formatNumber(pm.pendingAudits)}
                      </td>
                      <td className="p-3 text-center">
                        <Badge
                          variant="secondary"
                          className={
                            pm.completionRate >= 80
                              ? "bg-emerald-50 text-emerald-700 dark:bg-emerald-950/50 dark:text-emerald-400"
                              : pm.completionRate >= 50
                              ? "bg-blue-50 text-blue-700 dark:bg-blue-950/50 dark:text-blue-400"
                              : "bg-amber-50 text-amber-700 dark:bg-amber-950/50 dark:text-amber-400"
                          }
                        >
                          {pm.completionRate}%
                        </Badge>
                      </td>
                      <td className="p-3 text-right text-muted-foreground">
                        {formatNumber(pm.proformaCount)}
                      </td>
                      <td className="p-3 text-right font-bold text-foreground">
                        {formatCurrency(pm.totalAmount)}
                      </td>
                      <td className="p-3 text-center">
                        <Button
                          variant="ghost"
                          size="sm"
                          className="h-7 text-xs text-primary"
                          onClick={(e) => {
                            e.stopPropagation();
                            setSelectedPm(pm);
                          }}
                        >
                          Inspect
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </CardContent>

      {/* PM Drill-down Dialog */}
      <Dialog open={!!selectedPm} onOpenChange={(open) => !open && setSelectedPm(null)}>
        {selectedPm && (
          <DialogContent className="sm:max-w-xl">
            <DialogHeader>
              <div className="flex items-center gap-3">
                <Avatar className="size-12 border-2 border-primary/20">
                  {selectedPm.avatar && <AvatarImage src={selectedPm.avatar} />}
                  <AvatarFallback className="text-sm font-semibold">
                    {getInitials(selectedPm.name)}
                  </AvatarFallback>
                </Avatar>
                <div>
                  <DialogTitle className="text-lg font-bold">{selectedPm.name}</DialogTitle>
                  <DialogDescription className="text-xs text-muted-foreground">
                    {selectedPm.email} • Project Manager Portfolio
                  </DialogDescription>
                </div>
              </div>
            </DialogHeader>

            <div className="space-y-4 py-2">
              {/* Summary KPIs */}
              <div className="grid grid-cols-3 gap-3">
                <div className="bg-muted/40 p-3 rounded-xl border border-border/40 text-center">
                  <span className="text-xs text-muted-foreground block">Audits Managed</span>
                  <span className="text-xl font-bold text-foreground">
                    {formatNumber(selectedPm.totalAudits)}
                  </span>
                </div>
                <div className="bg-muted/40 p-3 rounded-xl border border-border/40 text-center">
                  <span className="text-xs text-muted-foreground block">Completion Rate</span>
                  <span className="text-xl font-bold text-emerald-600 dark:text-emerald-400">
                    {selectedPm.completionRate}%
                  </span>
                </div>
                <div className="bg-muted/40 p-3 rounded-xl border border-border/40 text-center">
                  <span className="text-xs text-muted-foreground block">Proforma Revenue</span>
                  <span className="text-xl font-bold text-primary">
                    {formatCurrency(selectedPm.totalAmount)}
                  </span>
                </div>
              </div>

              {/* Status Breakdown */}
              <div className="rounded-xl border border-border/60 p-4 space-y-3">
                <h5 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                  Audit Lifecycle Distribution
                </h5>
                <div className="space-y-2 text-xs">
                  <div className="flex items-center justify-between">
                    <span className="flex items-center gap-2 text-muted-foreground">
                      <CheckCircle2 className="size-4 text-emerald-500" />
                      Completed
                    </span>
                    <span className="font-semibold text-foreground">
                      {formatNumber(selectedPm.completedAudits)}
                    </span>
                  </div>
                  <div className="flex items-center justify-between">
                    <span className="flex items-center gap-2 text-muted-foreground">
                      <Clock className="size-4 text-indigo-500" />
                      Active / Assigned
                    </span>
                    <span className="font-semibold text-foreground">
                      {formatNumber(selectedPm.activeAudits)}
                    </span>
                  </div>
                  <div className="flex items-center justify-between">
                    <span className="flex items-center gap-2 text-muted-foreground">
                      <Layers className="size-4 text-sky-500" />
                      Scheduled
                    </span>
                    <span className="font-semibold text-foreground">
                      {formatNumber(selectedPm.scheduledAudits)}
                    </span>
                  </div>
                  <div className="flex items-center justify-between">
                    <span className="flex items-center gap-2 text-muted-foreground">
                      <AlertCircle className="size-4 text-amber-500" />
                      Pending Scheduling
                    </span>
                    <span className="font-semibold text-foreground">
                      {formatNumber(selectedPm.pendingAudits)}
                    </span>
                  </div>
                </div>
              </div>

              {/* Financial Breakdown */}
              <div className="rounded-xl border border-border/60 p-4 space-y-2 text-xs">
                <h5 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                  Financials
                </h5>
                <div className="flex items-center justify-between">
                  <span className="text-muted-foreground">Total Invoices (Proformas)</span>
                  <span className="font-semibold text-foreground">
                    {formatNumber(selectedPm.proformaCount)}
                  </span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-muted-foreground">Invoice Value (excl. GST)</span>
                  <span className="font-semibold text-foreground">
                    {formatCurrency(selectedPm.totalAmount)}
                  </span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-muted-foreground">GST (18%)</span>
                  <span className="font-semibold text-foreground">
                    {formatCurrency(selectedPm.totalGst)}
                  </span>
                </div>
                <div className="flex items-center justify-between pt-1 border-t border-border/40 font-bold">
                  <span>Gross Value</span>
                  <span className="text-primary">
                    {formatCurrency(selectedPm.totalAmount + selectedPm.totalGst)}
                  </span>
                </div>
              </div>

              {/* Quick Navigation Actions */}
              <div className="flex items-center justify-end gap-2 pt-2">
                <Button
                  variant="outline"
                  size="sm"
                  asChild
                  className="text-xs gap-1.5"
                >
                  <Link to="/proformas">
                    <ExternalLink className="size-3.5" />
                    View Proformas
                  </Link>
                </Button>
                <Button
                  variant="default"
                  size="sm"
                  asChild
                  className="text-xs gap-1.5"
                >
                  <Link to="/completed">
                    <CheckCircle2 className="size-3.5" />
                    Inspect Completed Audits
                  </Link>
                </Button>
              </div>
            </div>
          </DialogContent>
        )}
      </Dialog>
    </Card>
  );
};
