import {
  Breadcrumb,
  EditButton,
  Show,
} from "@/components/admin";
import { Link, useParams } from "react-router";
import { useRecordContext } from "ra-core";
import { BrandManager } from "./BrandManager";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Building, Phone, UserCheck } from "lucide-react";

const ClientShowContent = () => {
  const record = useRecordContext();
  if (!record) return null;

  return (
    <div className="flex flex-col gap-6 max-w-4xl">
      <Card>
        <CardHeader className="flex flex-row items-center justify-between pb-2">
          <CardTitle className="text-xl font-bold flex items-center gap-2">
            <Building className="w-5 h-5 text-primary" />
            {record.name}
            {record.active === false ? (
              <Badge
                variant="outline"
                className="text-muted-foreground bg-muted/60 border-border text-[11px] font-normal"
              >
                Inactive
              </Badge>
            ) : (
              <Badge
                variant="outline"
                className="text-emerald-700 bg-emerald-50 border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-400 dark:border-emerald-800 text-[11px] font-normal"
              >
                Active
              </Badge>
            )}
          </CardTitle>
          <EditButton record={record} />
        </CardHeader>
        <CardContent className="grid grid-cols-1 md:grid-cols-2 gap-4 pt-4">
          <div className="flex items-start gap-3 p-3 bg-secondary/50 rounded-lg">
            <UserCheck className="w-5 h-5 text-muted-foreground mt-0.5" />
            <div>
              <p className="text-xs font-medium text-muted-foreground">
                Regional Business Manager
              </p>
              <p className="text-sm font-semibold">
                {record.regionalBizMgr || "N/A"}
              </p>
            </div>
          </div>
          <div className="flex items-start gap-3 p-3 bg-secondary/50 rounded-lg">
            <Phone className="w-5 h-5 text-muted-foreground mt-0.5" />
            <div>
              <p className="text-xs font-medium text-muted-foreground">
                RBM Phone Number
              </p>
              <p className="text-sm font-semibold">
                {record.rbmNum || "N/A"}
              </p>
            </div>
          </div>
        </CardContent>
      </Card>

      <BrandManager clientId={record.id} clientName={record.name} />
    </div>
  );
};

export const ClientShow = () => {
  const { id } = useParams();

  return (
    <div className="space-y-4">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/clients">Clients</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Client Details</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Show id={id} disableBreadcrumb>
        <ClientShowContent />
      </Show>
    </div>
  );
};
