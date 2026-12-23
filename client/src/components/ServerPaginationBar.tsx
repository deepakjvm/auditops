import { useCallback, useEffect, useRef, useState } from "react";
import {
  ChevronLeft,
  ChevronRight,
  ChevronsLeft,
  ChevronsRight,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { cn } from "@/lib/utils";

export function useServerPagination(defaultPerPage: number, resetKey?: string) {
  const [page, setPage] = useState(1);
  const [perPage, setPerPage] = useState(defaultPerPage);
  const prevResetKeyRef = useRef(resetKey);

  const effectivePage = prevResetKeyRef.current !== resetKey ? 1 : page;

  useEffect(() => {
    if (prevResetKeyRef.current !== resetKey) {
      prevResetKeyRef.current = resetKey;
      setPage(1);
    }
  }, [resetKey]);

  const handlePerPageChange = useCallback((nextPerPage: number) => {
    setPerPage(nextPerPage);
    setPage(1);
  }, []);

  return {
    page: effectivePage,
    perPage,
    setPage,
    handlePerPageChange,
  };
}

export interface ServerPaginationBarProps {
  page: number;
  perPage: number;
  total?: number;
  itemCount: number;
  pageSizeOptions?: number[];
  onPageChange: (page: number) => void;
  onPerPageChange: (perPage: number) => void;
  isLoading?: boolean;
  itemLabel?: string;
  compact?: boolean;
  className?: string;
}

export const ServerPaginationBar = ({
  page,
  perPage,
  total,
  itemCount,
  pageSizeOptions = [10, 20, 50, 100],
  onPageChange,
  onPerPageChange,
  isLoading = false,
  itemLabel,
  compact = false,
  className,
}: ServerPaginationBarProps) => {
  const safePerPage = Math.max(1, perPage);
  const effectiveTotal = total ?? (page - 1) * safePerPage + itemCount;
  const totalPages = Math.max(1, Math.ceil(effectiveTotal / safePerPage));
  const safePage = Math.min(Math.max(1, page), totalPages);
  const startItem = itemCount === 0 ? 0 : (safePage - 1) * safePerPage + 1;
  const endItem = itemCount === 0 ? 0 : (safePage - 1) * safePerPage + itemCount;

  useEffect(() => {
    if (total != null && page > totalPages) {
      onPageChange(totalPages);
    }
  }, [total, page, totalPages, onPageChange]);

  return (
    <div
      className={cn(
        "flex flex-wrap items-center justify-between gap-2 px-3 py-2 text-xs text-muted-foreground border border-t-0 rounded-b-md bg-muted/20",
        compact && "px-2.5 py-1.5",
        className
      )}
    >
      <div className="flex items-center gap-2">
        <span>Page Size:</span>
        <Select
          value={String(safePerPage)}
          onValueChange={(val) => onPerPageChange(Number(val))}
          disabled={isLoading}
        >
          <SelectTrigger className="h-7 w-[72px] text-xs bg-background">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {pageSizeOptions.map((size) => (
              <SelectItem key={size} value={String(size)} className="text-xs">
                {size}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      <div className="flex items-center gap-3 sm:gap-4">
        <span>
          <span className="font-medium text-foreground">{startItem}</span> to{" "}
          <span className="font-medium text-foreground">{endItem}</span> of{" "}
          <span className="font-medium text-foreground">{effectiveTotal}</span>
          {itemLabel ? ` ${itemLabel}` : ""}
        </span>

        <div className="flex items-center gap-1">
          <Button
            type="button"
            variant="outline"
            size="icon"
            className="h-7 w-7 cursor-pointer"
            onClick={() => onPageChange(1)}
            disabled={isLoading || safePage <= 1}
            aria-label="First page"
            title="First page"
          >
            <ChevronsLeft className="h-3.5 w-3.5" />
          </Button>
          <Button
            type="button"
            variant="outline"
            size="icon"
            className="h-7 w-7 cursor-pointer"
            onClick={() => onPageChange(safePage - 1)}
            disabled={isLoading || safePage <= 1}
            aria-label="Previous page"
            title="Previous page"
          >
            <ChevronLeft className="h-3.5 w-3.5" />
          </Button>
          <span className="px-1.5 whitespace-nowrap">
            Page <span className="font-medium text-foreground">{safePage}</span> of{" "}
            <span className="font-medium text-foreground">{totalPages}</span>
          </span>
          <Button
            type="button"
            variant="outline"
            size="icon"
            className="h-7 w-7 cursor-pointer"
            onClick={() => onPageChange(safePage + 1)}
            disabled={isLoading || safePage >= totalPages}
            aria-label="Next page"
            title="Next page"
          >
            <ChevronRight className="h-3.5 w-3.5" />
          </Button>
          <Button
            type="button"
            variant="outline"
            size="icon"
            className="h-7 w-7 cursor-pointer"
            onClick={() => onPageChange(totalPages)}
            disabled={isLoading || safePage >= totalPages}
            aria-label="Last page"
            title="Last page"
          >
            <ChevronsRight className="h-3.5 w-3.5" />
          </Button>
        </div>
      </div>
    </div>
  );
};
