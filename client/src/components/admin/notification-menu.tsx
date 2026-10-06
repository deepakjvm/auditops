import React, { useState, useCallback } from "react";
import { useNavigate } from "react-router";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { formatDistanceToNow } from "date-fns";
import {
  Bell,
  BellOff,
  CheckCheck,
  Receipt,
  ClipboardCheck,
  AlertTriangle,
  CheckCircle2,
  Info,
  Trash2,
  ExternalLink,
  Loader2,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { apiUrl, httpClient } from "@/demo/dataProvider";
import { cn } from "@/lib/utils";

export interface NotificationItem {
  id: number;
  recipientEmail: string | null;
  recipientRole: string | null;
  title: string;
  message: string;
  type: string;
  link: string | null;
  isRead: boolean;
  createdAt: string;
  readAt: string | null;
}

export interface NotificationMenuProps {
  className?: string;
}

export function NotificationMenu({ className }: NotificationMenuProps) {
  const [open, setOpen] = useState(false);
  const [unreadOnly, setUnreadOnly] = useState(false);
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const token = typeof window !== "undefined" ? localStorage.getItem("token") : null;

  // 1. Fetch unread count (polled periodically)
  const unreadCountQuery = useQuery({
    queryKey: ["notifications", "unread-count"],
    queryFn: async () => {
      const { json } = await httpClient(`${apiUrl}/notifications/unread-count`);
      return (json?.unreadCount ?? 0) as number;
    },
    enabled: !!token,
    refetchInterval: 30000,
    staleTime: 10000,
  });

  const unreadCount = unreadCountQuery.data ?? 0;

  // 2. Fetch notifications list
  const notificationsQuery = useQuery({
    queryKey: ["notifications", "list", unreadOnly],
    queryFn: async () => {
      const { json } = await httpClient(
        `${apiUrl}/notifications?unreadOnly=${unreadOnly}&size=50`
      );
      return (json ?? []) as NotificationItem[];
    },
    enabled: !!token && open,
    refetchInterval: open ? 30000 : false,
    staleTime: 5000,
  });

  const notifications = notificationsQuery.data ?? [];

  // 3. Mark single notification as read
  const markAsReadMutation = useMutation({
    mutationFn: async (id: number) => {
      const { json } = await httpClient(`${apiUrl}/notifications/${id}/read`, {
        method: "PATCH",
      });
      return json;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["notifications"] });
    },
  });

  // 4. Mark all as read
  const markAllAsReadMutation = useMutation({
    mutationFn: async () => {
      const { json } = await httpClient(`${apiUrl}/notifications/read-all`, {
        method: "PATCH",
      });
      return json;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["notifications"] });
    },
  });

  // 5. Delete notification
  const deleteNotificationMutation = useMutation({
    mutationFn: async (id: number) => {
      await httpClient(`${apiUrl}/notifications/${id}`, {
        method: "DELETE",
      });
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["notifications"] });
    },
  });

  const handleNotificationClick = useCallback(
    (item: NotificationItem) => {
      if (!item.isRead) {
        markAsReadMutation.mutate(item.id);
      }
      if (item.link) {
        setOpen(false);
        if (item.link.startsWith("http://") || item.link.startsWith("https://")) {
          window.open(item.link, "_blank", "noopener,noreferrer");
        } else {
          navigate(item.link);
        }
      }
    },
    [markAsReadMutation, navigate]
  );

  const handleDelete = useCallback(
    (e: React.MouseEvent, id: number) => {
      e.stopPropagation();
      deleteNotificationMutation.mutate(id);
    },
    [deleteNotificationMutation]
  );

  const formatRelativeTime = (dateStr: string) => {
    try {
      const date = new Date(dateStr);
      if (isNaN(date.getTime())) return "";
      return formatDistanceToNow(date, { addSuffix: true });
    } catch {
      return "";
    }
  };

  const getIconForType = (type: string) => {
    switch (type?.toUpperCase()) {
      case "BILLING":
        return (
          <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-amber-100 text-amber-600 dark:bg-amber-950/60 dark:text-amber-400">
            <Receipt className="h-4 w-4" />
          </div>
        );
      case "AUDIT":
        return (
          <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-blue-100 text-blue-600 dark:bg-blue-950/60 dark:text-blue-400">
            <ClipboardCheck className="h-4 w-4" />
          </div>
        );
      case "WARNING":
        return (
          <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-amber-100 text-amber-600 dark:bg-amber-950/60 dark:text-amber-400">
            <AlertTriangle className="h-4 w-4" />
          </div>
        );
      case "SUCCESS":
        return (
          <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-emerald-100 text-emerald-600 dark:bg-emerald-950/60 dark:text-emerald-400">
            <CheckCircle2 className="h-4 w-4" />
          </div>
        );
      case "INFO":
      default:
        return (
          <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-sky-100 text-sky-600 dark:bg-sky-950/60 dark:text-sky-400">
            <Info className="h-4 w-4" />
          </div>
        );
    }
  };

  if (!token) {
    return null;
  }

  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger asChild>
        <Button
          variant="ghost"
          size="icon"
          className={cn("relative h-8 w-8 rounded-full", className)}
          aria-label="Notifications"
        >
          <Bell className="h-4 w-4" />
          {unreadCount > 0 && (
            <span className="absolute -top-1 -right-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-red-600 px-1 text-[10px] font-semibold text-white animate-in zoom-in-50">
              {unreadCount > 99 ? "99+" : unreadCount}
            </span>
          )}
        </Button>
      </PopoverTrigger>

      <PopoverContent
        align="end"
        sideOffset={8}
        className="w-80 sm:w-96 p-0 shadow-lg border rounded-lg overflow-hidden bg-popover"
      >
        {/* Header */}
        <div className="flex items-center justify-between px-4 py-3 border-b bg-muted/30">
          <div className="flex items-center gap-2">
            <h4 className="font-semibold text-sm">Notifications</h4>
            {unreadCount > 0 ? (
              <Badge variant="secondary" className="text-[10px] px-1.5 py-0 h-5">
                {unreadCount} new
              </Badge>
            ) : (
              <Badge variant="outline" className="text-[10px] px-1.5 py-0 h-5 text-muted-foreground">
                All caught up
              </Badge>
            )}
          </div>
          {unreadCount > 0 && (
            <Button
              variant="ghost"
              size="sm"
              className="h-7 text-xs px-2 gap-1 text-muted-foreground hover:text-foreground cursor-pointer"
              onClick={() => markAllAsReadMutation.mutate()}
              disabled={markAllAsReadMutation.isPending}
            >
              {markAllAsReadMutation.isPending ? (
                <Loader2 className="h-3 w-3 animate-spin" />
              ) : (
                <CheckCheck className="h-3.5 w-3.5" />
              )}
              <span>Mark all read</span>
            </Button>
          )}
        </div>

        {/* Filter bar */}
        <div className="flex items-center gap-1 px-4 py-1.5 border-b bg-muted/10 text-xs">
          <button
            type="button"
            onClick={() => setUnreadOnly(false)}
            className={cn(
              "px-2.5 py-1 rounded-md font-medium transition-colors cursor-pointer",
              !unreadOnly
                ? "bg-secondary text-secondary-foreground"
                : "text-muted-foreground hover:text-foreground"
            )}
          >
            All
          </button>
          <button
            type="button"
            onClick={() => setUnreadOnly(true)}
            className={cn(
              "px-2.5 py-1 rounded-md font-medium transition-colors cursor-pointer flex items-center gap-1.5",
              unreadOnly
                ? "bg-secondary text-secondary-foreground"
                : "text-muted-foreground hover:text-foreground"
            )}
          >
            Unread
            {unreadCount > 0 && (
              <span className="flex h-4 min-w-4 items-center justify-center rounded-full bg-red-500/20 text-red-600 dark:text-red-400 px-1 text-[10px] font-semibold">
                {unreadCount}
              </span>
            )}
          </button>
        </div>

        {/* Content list */}
        <div className="max-h-[380px] overflow-y-auto divide-y divide-border">
          {notificationsQuery.isLoading ? (
            <div className="flex flex-col items-center justify-center py-10 text-muted-foreground gap-2">
              <Loader2 className="h-5 w-5 animate-spin" />
              <span className="text-xs">Loading notifications...</span>
            </div>
          ) : notifications.length === 0 ? (
            <div className="flex flex-col items-center justify-center py-10 px-4 text-center">
              <div className="flex h-10 w-10 items-center justify-center rounded-full bg-muted/60 text-muted-foreground mb-2">
                <BellOff className="h-5 w-5" />
              </div>
              <p className="text-sm font-medium">
                {unreadOnly ? "No unread notifications" : "No notifications yet"}
              </p>
              <p className="text-xs text-muted-foreground mt-1 max-w-[220px]">
                {unreadOnly
                  ? "You have read all your notifications."
                  : "We'll let you know when important updates arrive."}
              </p>
            </div>
          ) : (
            notifications.map((item) => (
              <div
                key={item.id}
                onClick={() => handleNotificationClick(item)}
                className={cn(
                  "group relative flex items-start gap-3 p-3 transition-colors text-left",
                  item.link ? "cursor-pointer" : "cursor-default",
                  !item.isRead
                    ? "bg-primary/5 hover:bg-primary/10"
                    : "hover:bg-muted/50"
                )}
              >
                {getIconForType(item.type)}

                <div className="flex-1 min-w-0 space-y-1">
                  <div className="flex items-center justify-between gap-2">
                    <p
                      className={cn(
                        "text-xs leading-snug truncate",
                        !item.isRead ? "font-semibold text-foreground" : "font-medium text-foreground/90"
                      )}
                    >
                      {item.title}
                    </p>
                    {!item.isRead && (
                      <span
                        className="h-2 w-2 shrink-0 rounded-full bg-blue-600"
                        title="Unread"
                      />
                    )}
                  </div>

                  <p className="text-[11px] leading-relaxed text-muted-foreground line-clamp-2">
                    {item.message}
                  </p>

                  <div className="flex items-center justify-between pt-0.5 text-[10px] text-muted-foreground">
                    <span>{formatRelativeTime(item.createdAt)}</span>
                    <div className="flex items-center gap-1 opacity-0 group-hover:opacity-100 transition-opacity">
                      {item.link && (
                        <span className="flex items-center gap-0.5 text-primary hover:underline">
                          View
                          <ExternalLink className="h-2.5 w-2.5" />
                        </span>
                      )}
                      <button
                        type="button"
                        onClick={(e) => handleDelete(e, item.id)}
                        className="p-1 rounded hover:bg-destructive/10 hover:text-destructive text-muted-foreground transition-colors"
                        title="Delete notification"
                      >
                        <Trash2 className="h-3 w-3" />
                      </button>
                    </div>
                  </div>
                </div>
              </div>
            ))
          )}
        </div>
      </PopoverContent>
    </Popover>
  );
}
