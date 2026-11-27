import { Link } from "react-router";
import { History } from "lucide-react";
import { Breadcrumb } from "@/components/admin";
import { Card } from "@/components/ui/card";

export const ChangesAfterCompletionPage = () => {
  return (
    <div className="space-y-4 max-w-7xl mx-auto pb-10">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/audits">Audits</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>Change after scheduled</Breadcrumb.Item>
      </Breadcrumb>

      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 border-b pb-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight flex items-center gap-2">
            <History className="h-6 w-6 text-primary" />
            Changes After Scheduled
          </h1>
          <p className="text-sm text-muted-foreground mt-1">
            Audit modifications made after audits were already scheduled, comparing original values and updated values.
          </p>
        </div>
      </div>

      <Card className="p-12 text-center">
        <History className="w-10 h-10 text-muted-foreground/50 mx-auto mb-3" />
        <h3 className="text-base font-semibold">No changes after completion found</h3>
        <p className="text-xs text-muted-foreground mt-1 max-w-md mx-auto">
          When an audit that has already completed undergoes any detail updates via the PM Excel update flow, the changes will appear here.
        </p>
      </Card>
    </div>
  );
};

export default ChangesAfterCompletionPage;
