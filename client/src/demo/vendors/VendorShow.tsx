import {
  Breadcrumb,
  EditButton,
  Show,
} from "@/components/admin";
import { Link, useParams } from "react-router";
import { useRecordContext } from "ra-core";
import { VariableManager } from "./VariableManager";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Store, Phone } from "lucide-react";

const VendorShowContent = () => {
  const record = useRecordContext();
  if (!record) return null;

  return (
    <div className="flex flex-col gap-6 max-w-4xl">
      <Card>
        <CardHeader className="flex flex-row items-center justify-between pb-2">
          <CardTitle className="text-xl font-bold flex items-center gap-2">
            <Store className="w-5 h-5 text-primary" />
            {record.name}
          </CardTitle>
          <EditButton record={record} />
        </CardHeader>
        <CardContent className="grid grid-cols-1 md:grid-cols-2 gap-4 pt-4">
          <div className="flex items-start gap-3 p-3 bg-secondary/50 rounded-lg">
            <Phone className="w-5 h-5 text-muted-foreground mt-0.5" />
            <div>
              <p className="text-xs font-medium text-muted-foreground">
                Phone Number
              </p>
              <p className="text-sm font-semibold">
                {record.phoneNum || "N/A"}
              </p>
            </div>
          </div>
        </CardContent>
      </Card>

      <VariableManager vendorId={record.id} vendorName={record.name} />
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
