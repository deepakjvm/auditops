import { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { AgGridReact } from "ag-grid-react";
import {
  AllCommunityModule,
  ColDef,
  ICellRendererParams,
  ModuleRegistry,
} from "ag-grid-community";
import {
  Eye,
  Search,
  UserX,
} from "lucide-react";
import { apiUrl } from "../dataProvider";
import { Breadcrumb } from "@/components/admin";
import { useTheme } from "@/components/admin/use-theme";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { AuditDetailsSheet } from "../audits/AuditDetailsSheet";
import {
  getAuditCityName,
  getAuditClientName,
  getAuditLocationCode,
  getAuditLocationName,
} from "@/lib/auditLocation";

ModuleRegistry.registerModules([AllCommunityModule]);

export const AuditorAssignmentRemovedPage = () => {
  const [searchQuery, setSearchQuery] = useState("");
  const [selectedAuditId, setSelectedAuditId] = useState<number | null>(null);

  const { theme } = useTheme();
  const isDark =
    theme === "dark" ||
    (theme === "system" &&
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-color-scheme: dark)").matches);
  const gridThemeClass = isDark ? "ag-theme-quartz-dark" : "ag-theme-quartz";

  const { data: audits = [], isLoading, error } = useQuery<any[]>({
    queryKey: ["audits", "assignment-removed"],
    queryFn: async () => {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }
      const res = await fetch(`${apiUrl}/audits/assignment-removed`, { headers });
      if (!res.ok) {
        throw new Error("Failed to fetch assignment removed audits");
      }
      return res.json();
    },
  });

  const filteredAudits = useMemo(() => {
    if (!searchQuery.trim()) return audits;
    const q = searchQuery.toLowerCase().trim();
    return audits.filter((a) => {
      const id = String(a.id || "");
      const storeName = (getAuditLocationName(a) || a.store?.storeName || "").toLowerCase();
      const storeCode = (getAuditLocationCode(a) || a.store?.storeCode || "").toLowerCase();
      const city = (getAuditCityName(a) || "").toLowerCase();
      const client = (getAuditClientName(a) || "").toLowerCase();
      return (
        id.includes(q) ||
        storeName.includes(q) ||
        storeCode.includes(q) ||
        city.includes(q) ||
        client.includes(q)
      );
    });
  }, [audits, searchQuery]);

  const columnDefs = useMemo<ColDef[]>(
    () => [
      {
        headerName: "Audit #",
        field: "id",
        width: 100,
        pinned: "left",
        cellRenderer: (params: ICellRendererParams) => (
          <span className="font-mono text-xs font-semibold">#{params.value}</span>
        ),
      },
      {
        headerName: "Audit Date",
        field: "scheduledDate",
        width: 130,
        cellRenderer: (params: ICellRendererParams) => {
          const val = params.value || params.data?.auditDate;
          return <span className="text-xs">{val || "-"}</span>;
        },
      },
      {
        headerName: "Store Name",
        field: "store.storeName",
        minWidth: 160,
        flex: 1.2,
        cellRenderer: (params: ICellRendererParams) => (
          <span className="font-medium text-xs truncate">
            {getAuditLocationName(params.data) || params.data?.store?.storeName || "-"}
          </span>
        ),
      },
      {
        headerName: "Store Code",
        field: "store.storeCode",
        width: 120,
        cellRenderer: (params: ICellRendererParams) => (
          <span className="font-mono text-xs text-muted-foreground">
            {getAuditLocationCode(params.data) || params.data?.store?.storeCode || "-"}
          </span>
        ),
      },
      {
        headerName: "Client",
        field: "store.brand.client.name",
        width: 140,
        cellRenderer: (params: ICellRendererParams) => (
          <span className="text-xs">
            {getAuditClientName(params.data) || "-"}
          </span>
        ),
      },
      {
        headerName: "City",
        field: "store.city.name",
        width: 130,
        cellRenderer: (params: ICellRendererParams) => (
          <Badge variant="outline" className="text-[11px] font-normal">
            {getAuditCityName(params.data) || "-"}
          </Badge>
        ),
      },
      {
        headerName: "Status",
        field: "status",
        width: 120,
        cellRenderer: (params: ICellRendererParams) => (
          <Badge variant="secondary" className="text-[10px] uppercase font-bold">
            {params.value || "UNASSIGNED"}
          </Badge>
        ),
      },
      {
        headerName: "Access",
        width: 120,
        cellRenderer: () => (
          <Badge
            variant="outline"
            className="text-[10px] text-amber-700 dark:text-amber-300 border-amber-500/40 bg-amber-500/10"
          >
            Read-only
          </Badge>
        ),
      },
      {
        headerName: "Actions",
        width: 90,
        pinned: "right",
        cellRenderer: (params: ICellRendererParams) => (
          <Button
            variant="ghost"
            size="sm"
            className="h-7 w-7 p-0"
            title="View Details"
            onClick={() => setSelectedAuditId(params.data?.id)}
          >
            <Eye className="h-4 w-4 text-primary" />
          </Button>
        ),
      },
    ],
    []
  );

  return (
    <div className="space-y-4 max-w-7xl mx-auto pb-10">
      <Breadcrumb>
        <Breadcrumb.Item>Auditor</Breadcrumb.Item>
        <Breadcrumb.Item>Assignment removed</Breadcrumb.Item>
      </Breadcrumb>

      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 border-b pb-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight flex items-center gap-2">
            <UserX className="h-6 w-6 text-amber-500" />
            Assignment Removed Audits
          </h1>
          <p className="text-sm text-muted-foreground mt-1">
            Audits that were previously assigned to you but have had assignment removed. You have read-only access to view their details and previously uploaded documents.
          </p>
        </div>

        <div className="flex items-center gap-2 w-full sm:w-auto">
          <div className="relative w-full sm:w-72">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              placeholder="Search store, code, client, city..."
              className="pl-8 text-xs h-9"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
          </div>
        </div>
      </div>

      {isLoading && (
        <div className="py-20 text-center text-sm text-muted-foreground">
          Loading unassigned audits...
        </div>
      )}

      {error && (
        <Card className="border-destructive/30 bg-destructive/5 p-6 text-center text-sm text-destructive">
          Failed to load unassigned audits: {error instanceof Error ? error.message : "Server error"}
        </Card>
      )}

      {!isLoading && filteredAudits.length === 0 && (
        <Card className="p-12 text-center">
          <UserX className="w-10 h-10 text-muted-foreground/50 mx-auto mb-3" />
          <h3 className="text-base font-semibold">No removed assignments</h3>
          <p className="text-xs text-muted-foreground mt-1 max-w-md mx-auto">
            You do not have any audits where your assignment was removed.
          </p>
        </Card>
      )}

      {!isLoading && filteredAudits.length > 0 && (
        <div
          className={`${gridThemeClass} w-full h-[550px] rounded-lg border shadow-xs overflow-hidden`}
        >
          <AgGridReact
            rowData={filteredAudits}
            columnDefs={columnDefs}
            defaultColDef={{
              resizable: true,
              sortable: true,
            }}
          />
        </div>
      )}

      {selectedAuditId && (
        <AuditDetailsSheet
          auditId={selectedAuditId}
          open={Boolean(selectedAuditId)}
          onClose={() => setSelectedAuditId(null)}
        />
      )}
    </div>
  );
};
export default AuditorAssignmentRemovedPage;
