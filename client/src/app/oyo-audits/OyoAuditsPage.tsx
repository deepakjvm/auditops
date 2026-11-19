import { Building2 } from "lucide-react";
import { Link } from "react-router";
import { Breadcrumb } from "@/components/admin";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";

export function OyoAuditsPage() {
  return (
    <div className="flex flex-col gap-6 p-6">
      <div className="flex flex-col gap-2">
        <Breadcrumb>
          <Breadcrumb.Item>
            <Link to="/">Dashboard</Link>
          </Breadcrumb.Item>
          <Breadcrumb.PageItem>Oyo Audits</Breadcrumb.PageItem>
        </Breadcrumb>
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="flex size-10 items-center justify-center rounded-lg bg-primary/10 text-primary">
              <Building2 className="size-5" />
            </div>
            <div>
              <h1 className="text-2xl font-semibold tracking-tight">Oyo Audits</h1>
              <p className="text-sm text-muted-foreground">
                Manage Oyo hotel audits, assignments, check-in selfies, and room photos.
              </p>
            </div>
          </div>
        </div>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Oyo Audits</CardTitle>
          <CardDescription>
            Dedicated Oyo audit tracking and hotel properties.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="flex flex-col items-center justify-center py-12 text-center">
            <div className="flex size-12 items-center justify-center rounded-full bg-muted text-muted-foreground mb-4">
              <Building2 className="size-6" />
            </div>
            <h3 className="text-lg font-medium text-foreground">Oyo Module Initialized</h3>
            <p className="mt-1 text-sm text-muted-foreground max-w-sm">
              The dedicated Oyo entities (Hotel, Address, OyoAudit, Room Photos) have been created. Auditing workflows and seeding data can now be configured.
            </p>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
