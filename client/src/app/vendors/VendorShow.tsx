import {
  Breadcrumb,
  EditButton,
  Show,
} from "@/components/admin";
import { Link, useParams } from "react-router";
import { useRecordContext } from "ra-core";
import { VariableManager } from "./VariableManager";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Store, FileText, ExternalLink, Download, Phone } from "lucide-react";
import { Button } from "@/components/ui/button";

const VendorShowContent = () => {
  const record = useRecordContext();
  if (!record) return null;

  return (
    <div className="flex flex-col gap-6 max-w-4xl">
      <Card>
        <CardHeader className="flex flex-row items-center justify-between pb-2">
          <div>
            <CardTitle className="text-xl font-bold flex items-center gap-2">
              <Store className="w-5 h-5 text-primary" />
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
            {record.phoneNum && (
              <p className="text-xs text-muted-foreground flex items-center gap-1.5 mt-1">
                <Phone className="w-3.5 h-3.5 text-primary" />
                <a
                  href={`tel:${record.phoneNum}`}
                  className="hover:underline text-foreground font-medium"
                >
                  {record.phoneNum}
                </a>
              </p>
            )}
          </div>
          <EditButton record={record} />
        </CardHeader>
        <CardContent className="pt-4 space-y-4">
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-6 gap-3 p-3 bg-secondary/30 rounded-lg border text-xs">
            <div>
              <span className="text-muted-foreground block text-[11px]">Phone Number</span>
              <span className="font-semibold text-foreground">
                {record.phoneNum ? (
                  <a href={`tel:${record.phoneNum}`} className="hover:underline">
                    {record.phoneNum}
                  </a>
                ) : (
                  <span className="text-muted-foreground italic">None</span>
                )}
              </span>
            </div>
            <div>
              <span className="text-muted-foreground block text-[11px]">Day Fee</span>
              <span className="font-semibold text-foreground">
                {record.dayFee != null
                  ? `₹${Number(record.dayFee).toLocaleString("en-IN")}`
                  : record.fee != null
                  ? `₹${Number(record.fee).toLocaleString("en-IN")}`
                  : <span className="text-muted-foreground italic">-</span>}
              </span>
            </div>
            <div>
              <span className="text-muted-foreground block text-[11px]">Night Fee</span>
              <span className="font-semibold text-foreground">
                {record.nightFee != null
                  ? `₹${Number(record.nightFee).toLocaleString("en-IN")}`
                  : <span className="text-muted-foreground italic">-</span>}
              </span>
            </div>
            <div>
              <span className="text-muted-foreground block text-[11px]">Last Used for Auditing</span>
              <span className="font-semibold text-foreground">
                {record.lastUsedForAuditingDate
                  ? new Date(record.lastUsedForAuditingDate).toLocaleDateString("en-IN", {
                      day: "numeric",
                      month: "short",
                      year: "numeric",
                    })
                  : "Never"}
              </span>
            </div>
            <div>
              <span className="text-muted-foreground block text-[11px]">PM Responsible</span>
              <span className="font-semibold text-foreground">
                {record.createdByName || record.createdByEmail || "-"}
              </span>
            </div>
            <div>
              <span className="text-muted-foreground block text-[11px]">Created Date</span>
              <span className="font-semibold text-foreground">
                {record.createdAt
                  ? new Date(record.createdAt).toLocaleDateString("en-IN", {
                      day: "numeric",
                      month: "short",
                      year: "numeric",
                    })
                  : "-"}
              </span>
            </div>
          </div>

          <h3 className="text-sm font-semibold text-muted-foreground uppercase tracking-wider">
            Vendor Documents
          </h3>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div className="flex flex-col justify-between p-4 bg-secondary/30 rounded-lg border">
              <div>
                <div className="flex items-center gap-2 mb-1">
                  <FileText className="w-4 h-4 text-primary" />
                  <span className="font-semibold text-sm">Agreement</span>
                </div>
                <p className="text-xs text-muted-foreground">
                  {record.agreementUrl
                    ? "Vendor agreement contract"
                    : "No agreement document attached"}
                </p>
              </div>
              {record.agreementUrl ? (
                <div className="flex items-center gap-2 mt-4 pt-2 border-t">
                  <Button variant="outline" size="sm" asChild className="h-8 text-xs">
                    <a
                      href={record.agreementUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="flex items-center gap-1.5"
                    >
                      <ExternalLink className="w-3.5 h-3.5" />
                      View Document
                    </a>
                  </Button>
                  <Button variant="ghost" size="sm" asChild className="h-8 text-xs">
                    <a
                      href={record.agreementUrl}
                      download
                      className="flex items-center gap-1.5"
                    >
                      <Download className="w-3.5 h-3.5" />
                      Download
                    </a>
                  </Button>
                </div>
              ) : (
                <span className="text-xs text-muted-foreground italic mt-4">
                  Not available
                </span>
              )}
            </div>

            <div className="flex flex-col justify-between p-4 bg-secondary/30 rounded-lg border">
              <div>
                <div className="flex items-center gap-2 mb-1">
                  <FileText className="w-4 h-4 text-primary" />
                  <span className="font-semibold text-sm">Commercial</span>
                </div>
                <p className="text-xs text-muted-foreground">
                  {record.commercialUrl
                    ? "Commercial terms & pricing document"
                    : "No commercial document attached"}
                </p>
              </div>
              {record.commercialUrl ? (
                <div className="flex items-center gap-2 mt-4 pt-2 border-t">
                  <Button variant="outline" size="sm" asChild className="h-8 text-xs">
                    <a
                      href={record.commercialUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="flex items-center gap-1.5"
                    >
                      <ExternalLink className="w-3.5 h-3.5" />
                      View Document
                    </a>
                  </Button>
                  <Button variant="ghost" size="sm" asChild className="h-8 text-xs">
                    <a
                      href={record.commercialUrl}
                      download
                      className="flex items-center gap-1.5"
                    >
                      <Download className="w-3.5 h-3.5" />
                      Download
                    </a>
                  </Button>
                </div>
              ) : (
                <span className="text-xs text-muted-foreground italic mt-4">
                  Not available
                </span>
              )}
            </div>
          </div>
        </CardContent>
      </Card>

      <VariableManager
        vendorId={record.id}
        vendorName={record.name}
        vendorPhone={record.phoneNum}
      />
    </div>
  );
};

export const VendorShow = () => {
  const { id } = useParams();

  return (
    <div className="space-y-4">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/vendors">Vendors</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Vendor Details</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Show id={id} disableBreadcrumb>
        <VendorShowContent />
      </Show>
    </div>
  );
};
