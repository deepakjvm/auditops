import { useState } from "react";
import { Link } from "react-router";
import { fetchRelatedRecords, useDataProvider, useNotify } from "ra-core";
import type { Exporter } from "ra-core";
import { Download, Plus, RefreshCw } from "lucide-react";

import { Breadcrumb } from "@/components/admin";
import { Button } from "@/components/ui/button";
import { fetchAllListRecords } from "@/lib/exportUtils";

interface DirectoryHeaderProps {
  title: string;
  resource: string;
  createTo?: string;
  sort?: { field: string; order: "ASC" | "DESC" };
  filter?: Record<string, any>;
  exporter: Exporter<any>;
  isPending?: boolean;
  onRefresh?: () => void;
}

/**
 * Shared standalone header and toolbar for AG Grid directory pages without React-Admin <List>.
 */
export const DirectoryHeader = ({
  title,
  resource,
  createTo,
  sort = { field: "name", order: "ASC" },
  filter = {},
  exporter,
  isPending,
  onRefresh,
}: DirectoryHeaderProps) => {
  const dataProvider = useDataProvider();
  const notify = useNotify();
  const [isExporting, setIsExporting] = useState(false);

  const handleExport = async () => {
    setIsExporting(true);
    try {
      const records = await fetchAllListRecords(dataProvider, resource, {
        sort,
        filter,
      });
      await exporter(
        records,
        fetchRelatedRecords(dataProvider),
        dataProvider,
        resource
      );
    } catch (error) {
      console.error(error);
      notify("HTTP Error", { type: "error" });
    } finally {
      setIsExporting(false);
    }
  };

  return (
    <div className="space-y-3 mb-4">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>{title}</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-2xl font-bold tracking-tight">{title}</h2>
        <div className="flex items-center gap-2">
          {createTo && (
            <Button size="sm" className="h-9 gap-1.5 text-xs" asChild>
              <Link to={createTo}>
                <Plus className="w-3.5 h-3.5" />
                Create
              </Link>
            </Button>
          )}
          {onRefresh && (
            <Button
              variant="outline"
              size="sm"
              onClick={onRefresh}
              disabled={isPending}
              className="h-9 gap-1.5 text-xs cursor-pointer"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isPending ? "animate-spin" : ""}`} />
              Refresh
            </Button>
          )}
          <Button
            variant="outline"
            size="sm"
            onClick={handleExport}
            disabled={isExporting}
            className="h-9 gap-1.5 text-xs cursor-pointer"
          >
            <Download className="w-3.5 h-3.5" />
            Export
          </Button>
        </div>
      </div>
    </div>
  );
};
