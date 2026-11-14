import { useMemo, useState } from "react";
import { Link } from "react-router";
import { useQuery } from "@tanstack/react-query";
import {
  Clock,
  History,
  Search,
  User,
} from "lucide-react";
import { apiUrl } from "../dataProvider";
import { Breadcrumb } from "@/components/admin";
import { Badge } from "@/components/ui/badge";
import {
  Card,
  CardContent,
  CardHeader,
} from "@/components/ui/card";
import { Input } from "@/components/ui/input";

export interface PostCompletionChange {
  id: number;
  audit?: {
    id: number;
    auditDate?: string;
    store?: {
      storeCode?: string;
      storeName?: string;
      city?: { name?: string };
      brand?: { name?: string; client?: { name?: string } };
    };
    proforma?: {
      number?: string;
    };
  };
  updatedByName?: string;
  updatedByEmail?: string;
  updateNote?: string;
  changedAt: string;
  oldValuesJson: string;
  newValuesJson: string;
}

const FIELD_LABELS: Record<string, string> = {
  auditDate: "Audit Date",
  partyCode: "Party / Store Code",
  partyName: "Party / Store Name",
  shift: "Shift",
  fromTime: "From Time",
  toTime: "To Time",
  brand: "Brand",
  city: "City",
  phone: "Phone",
  email: "Email",
  address: "Address",
  storeType: "Store Type",
  commercial: "Commercial",
  stockQty: "SOH",
  stockValue: "Stock Value",
  stockistType: "Sub/Super-stockist",
  internalTeam: "Internal Auditors",
  vendor: "Vendor",
  vendorPhone: "Vendor Phone",
  vendorFee: "Vendor Fee",
  vendorAgents: "Vendor Agents",
  vendorAgentPhones: "Vendor Agent Phones",
  freelancers: "Freelancers",
  freelancersPhone: "Freelancers Phone",
  freelancersFee: "Freelancers Fee",
  notes: "Notes",
  updateNote: "Update Note",
};

export const ChangesAfterCompletionPage = () => {
  const [searchQuery, setSearchQuery] = useState("");

  const { data: changes = [], isLoading, error } = useQuery<PostCompletionChange[]>({
    queryKey: ["audits", "post-completion-changes"],
    queryFn: async () => {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }
      const res = await fetch(`${apiUrl}/audits/post-completion-changes`, { headers });
      if (!res.ok) {
        throw new Error("Failed to fetch post-completion changes");
      }
      return res.json();
    },
  });

  const filteredChanges = useMemo(() => {
    if (!searchQuery.trim()) return changes;
    const q = searchQuery.toLowerCase().trim();
    return changes.filter((c) => {
      const auditId = String(c.audit?.id || "");
      const storeCode = (c.audit?.store?.storeCode || "").toLowerCase();
      const storeName = (c.audit?.store?.storeName || "").toLowerCase();
      const updatedBy = (c.updatedByName || "").toLowerCase();
      const updateNote = (c.updateNote || "").toLowerCase();
      return (
        auditId.includes(q) ||
        storeCode.includes(q) ||
        storeName.includes(q) ||
        updatedBy.includes(q) ||
        updateNote.includes(q)
      );
    });
  }, [changes, searchQuery]);

  const formatDate = (isoString?: string) => {
    if (!isoString) return "-";
    try {
      const d = new Date(isoString);
      return d.toLocaleDateString("en-IN", {
        day: "2-digit",
        month: "short",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit",
      });
    } catch {
      return isoString;
    }
  };

  const parseJsonSafe = (jsonStr?: string): Record<string, any> => {
    if (!jsonStr) return {};
    try {
      return JSON.parse(jsonStr);
    } catch {
      return {};
    }
  };

  return (
    <div className="space-y-4 max-w-7xl mx-auto pb-10">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/audits">Audits</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>Change after completion</Breadcrumb.Item>
      </Breadcrumb>

      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 border-b pb-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight flex items-center gap-2">
            <History className="h-6 w-6 text-primary" />
            Changes After Completion
          </h1>
          <p className="text-sm text-muted-foreground mt-1">
            Audit modifications made after audits were already completed, comparing original values and updated values.
          </p>
        </div>

        <div className="flex items-center gap-2 w-full sm:w-auto">
          <div className="relative w-full sm:w-72">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              placeholder="Search by Audit ID, store, user..."
              className="pl-8 text-xs h-9"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
          </div>
        </div>
      </div>

      {isLoading && (
        <div className="py-20 text-center text-sm text-muted-foreground">
          Loading post-completion change logs...
        </div>
      )}

      {error && (
        <Card className="border-destructive/30 bg-destructive/5 p-6 text-center text-sm text-destructive">
          Failed to load changes: {error instanceof Error ? error.message : "Server error"}
        </Card>
      )}

      {!isLoading && filteredChanges.length === 0 && (
        <Card className="p-12 text-center">
          <History className="w-10 h-10 text-muted-foreground/50 mx-auto mb-3" />
          <h3 className="text-base font-semibold">No changes after completion found</h3>
          <p className="text-xs text-muted-foreground mt-1 max-w-md mx-auto">
            When an audit that has already completed undergoes any detail updates via the PM Excel update flow, the changes will appear here.
          </p>
        </Card>
      )}

      <div className="space-y-4">
        {filteredChanges.map((change) => {
          const oldVals = parseJsonSafe(change.oldValuesJson);
          const newVals = parseJsonSafe(change.newValuesJson);
          const changedKeys = Array.from(
            new Set([...Object.keys(oldVals), ...Object.keys(newVals)])
          ).filter((k) => k !== "updateNote");

          return (
            <Card key={change.id} className="border shadow-xs overflow-hidden">
              <CardHeader className="p-4 bg-muted/20 border-b">
                <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2">
                  <div className="flex items-center gap-3">
                    <Badge variant="outline" className="font-mono text-xs px-2 py-0.5 font-bold">
                      Audit #{change.audit?.id}
                    </Badge>
                    <span className="font-semibold text-sm">
                      {change.audit?.store?.storeName || "Unknown Store"}
                    </span>
                    {change.audit?.store?.storeCode && (
                      <span className="text-xs text-muted-foreground">
                        ({change.audit.store.storeCode})
                      </span>
                    )}
                    {change.audit?.store?.city?.name && (
                      <Badge variant="secondary" className="text-[11px] font-normal">
                        {change.audit.store.city.name}
                      </Badge>
                    )}
                  </div>

                  <div className="flex items-center gap-3 text-xs text-muted-foreground">
                    <span className="flex items-center gap-1">
                      <User className="w-3.5 h-3.5 text-primary" />
                      {change.updatedByName || change.updatedByEmail || "PM"}
                    </span>
                    <span className="flex items-center gap-1">
                      <Clock className="w-3.5 h-3.5 text-muted-foreground" />
                      {formatDate(change.changedAt)}
                    </span>
                  </div>
                </div>

                {change.updateNote && (
                  <div className="mt-2.5 bg-amber-500/10 border border-amber-500/20 rounded p-2.5 text-xs text-amber-800 dark:text-amber-300">
                    <span className="font-semibold mr-1">Update Note:</span>
                    {change.updateNote}
                  </div>
                )}
              </CardHeader>

              <CardContent className="p-0">
                {changedKeys.length === 0 ? (
                  <div className="p-4 text-xs text-muted-foreground">
                    No field differences recorded.
                  </div>
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full text-xs text-left border-collapse">
                      <thead className="bg-muted/40 border-b text-[11px] font-semibold text-muted-foreground uppercase tracking-wider">
                        <tr>
                          <th className="py-2.5 px-4 w-[220px]">Field</th>
                          <th className="py-2.5 px-4">
                            Values (Old Values on Top • New Values at the Bottom)
                          </th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-border">
                        {changedKeys.map((key) => {
                          const oldV = oldVals[key];
                          const newV = newVals[key];
                          const label = FIELD_LABELS[key] || key;

                          return (
                            <tr key={key} className="hover:bg-muted/10 transition-colors">
                              <td className="py-3 px-4 font-medium text-foreground align-top">
                                {label}
                              </td>
                              <td className="py-3 px-4 space-y-1.5">
                                {/* Old value on top */}
                                <div className="flex items-center gap-2">
                                  <Badge
                                    variant="outline"
                                    className="text-[10px] uppercase font-bold text-destructive/80 border-destructive/30 bg-destructive/5 shrink-0 w-12 text-center justify-center"
                                  >
                                    OLD
                                  </Badge>
                                  <span className="text-destructive/90 line-through font-mono text-xs">
                                    {oldV != null && String(oldV).trim() !== ""
                                      ? String(oldV)
                                      : "(empty)"}
                                  </span>
                                </div>

                                {/* New value at the bottom */}
                                <div className="flex items-center gap-2">
                                  <Badge
                                    variant="outline"
                                    className="text-[10px] uppercase font-bold text-emerald-600 border-emerald-500/30 bg-emerald-500/10 shrink-0 w-12 text-center justify-center"
                                  >
                                    NEW
                                  </Badge>
                                  <span className="text-emerald-700 dark:text-emerald-400 font-semibold font-mono text-xs">
                                    {newV != null && String(newV).trim() !== ""
                                      ? String(newV)
                                      : "(empty)"}
                                  </span>
                                </div>
                              </td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>
                )}
              </CardContent>
            </Card>
          );
        })}
      </div>
    </div>
  );
};
export default ChangesAfterCompletionPage;
