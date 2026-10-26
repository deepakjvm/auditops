import { useParams } from "react-router";
import { RecordField, Show } from "@/components/admin";
import { Mail } from "lucide-react";
import { ClientAuditBreadcrumb } from "../audits/ClientAuditBreadcrumb";
import { BillingList } from "./BillingList";

export const BillingShow = () => {
  const { clientId } = useParams();

  return (
    <div className="space-y-4">
      <ClientAuditBreadcrumb
        parentPath="/billing"
        parentTitle="Billing"
        clientId={clientId}
      />

      {clientId && (
        <Show resource="clients" id={clientId} disableBreadcrumb>
          <div className="grid grid-cols-2 md:grid-cols-4 gap-4 p-4 border rounded-md bg-muted/40 shadow-xs">
            <div>
              <div className="text-xs text-muted-foreground font-medium">Client</div>
              <RecordField source="name" className="text-base font-semibold" />
            </div>
            <div>
              <div className="text-xs text-muted-foreground font-medium">Contact Person</div>
              <RecordField source="contactPerson" className="text-base font-medium" />
            </div>
            <div>
              <div className="text-xs text-muted-foreground font-medium">Regional Biz. Manager</div>
              <RecordField source="regionalBizMgr" className="text-base font-medium" />
            </div>
            <div>
              <div className="text-xs text-muted-foreground font-medium">RBM Contact</div>
              <div className="text-base font-medium">
                <RecordField source="rbmNum" />
                <RecordField
                  source="rbmEmail"
                  render={(record: any) =>
                    record?.rbmEmail ? (
                      <span className="text-xs text-muted-foreground flex items-center gap-1 mt-0.5">
                        <Mail className="size-3" />
                        {record.rbmEmail}
                      </span>
                    ) : null
                  }
                />
              </div>
            </div>
          </div>
        </Show>
      )}

      <BillingList initialClientId={clientId} hideBreadcrumb />
    </div>
  );
};

