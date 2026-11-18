import { useMemo } from "react";
import {
  Breadcrumb,
  Create,
  SimpleForm,
  TextInput,
  NumberInput,
  ArrayInput,
  SimpleFormIterator,
  FileInput,
  FileField,
} from "@/components/admin";
import { Link } from "react-router";
import { required, useGetList } from "ra-core";
import { useWatch } from "react-hook-form";
import { phoneNumber } from "@/lib/validators";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { AlertTriangle, ExternalLink, CheckCircle2 } from "lucide-react";
import { Vendor } from "../types";

const SimilarVendorsPanel = () => {
  const enteredName = useWatch({ name: "name" });
  const enteredPhone = useWatch({ name: "phoneNum" });
  const { data: allVendors } = useGetList<Vendor>("vendors", {
    pagination: { page: 1, perPage: 200 },
    sort: { field: "name", order: "ASC" },
  });

  const queryName = (enteredName || "").trim().toLowerCase();
  const queryPhoneDigits = (enteredPhone || "").replace(/\D/g, "");

  const similarVendors = useMemo(() => {
    if (!allVendors) return [];
    const hasNameQuery = queryName.length >= 2;
    const hasPhoneQuery = queryPhoneDigits.length >= 4;

    if (!hasNameQuery && !hasPhoneQuery) return [];

    const queryTokens = queryName.split(/\s+/).filter((t: string) => t.length >= 2);

    return allVendors.filter((vendor) => {
      // 1. Phone match
      if (hasPhoneQuery && vendor.phoneNum) {
        const vendorDigits = vendor.phoneNum.replace(/\D/g, "");
        if (vendorDigits.includes(queryPhoneDigits) || queryPhoneDigits.includes(vendorDigits)) {
          return true;
        }
      }
      // 2. Name match
      if (hasNameQuery) {
        const vName = (vendor.name || "").toLowerCase();
        if (vName.includes(queryName) || queryName.includes(vName)) return true;
        if (queryTokens.some((token: string) => token.length >= 3 && vName.includes(token))) {
          return true;
        }
      }
      return false;
    });
  }, [queryName, queryPhoneDigits, allVendors]);

  const hasNameQuery = queryName.length >= 2;
  const hasPhoneQuery = queryPhoneDigits.length >= 4;
  if (!hasNameQuery && !hasPhoneQuery) return null;

  return (
    <div className="w-full my-2">
      {similarVendors.length > 0 ? (
        <Card className="border-amber-300 bg-amber-50/60 dark:bg-amber-950/20 shadow-xs">
          <CardHeader className="py-2.5 px-3">
            <div className="flex items-center gap-2 text-amber-800 dark:text-amber-200">
              <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0" />
              <CardTitle className="text-xs font-semibold">
                Similar Vendors Already Exist ({similarVendors.length})
              </CardTitle>
            </div>
            <CardDescription className="text-[11px] text-amber-700 dark:text-amber-300">
              Please review the following existing vendors to avoid creating a duplicate:
            </CardDescription>
          </CardHeader>
          <CardContent className="px-3 pb-3 pt-0">
            <div className="space-y-2 max-h-64 overflow-y-auto pr-1">
              {similarVendors.map((sv) => {
                const agents = sv.variables || [];
                const createdDateStr = sv.createdAt
                  ? new Date(sv.createdAt).toLocaleDateString("en-IN", {
                      day: "numeric",
                      month: "short",
                      year: "numeric",
                    })
                  : "-";
                const pmName =
                  sv.createdByName || sv.createdByEmail || "Not recorded";

                return (
                  <div
                    key={sv.id}
                    className="p-2.5 rounded-md border border-amber-200/90 bg-background flex flex-col gap-1.5 text-xs shadow-xs"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-semibold text-foreground text-sm">
                        {sv.name}
                      </span>
                      <Button
                        variant="outline"
                        size="sm"
                        asChild
                        className="h-6 text-[11px] px-2"
                      >
                        <Link to={`/vendors/${sv.id}/show`} target="_blank">
                          View Vendor
                          <ExternalLink className="w-3 h-3 ml-1" />
                        </Link>
                      </Button>
                    </div>

                    <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-muted-foreground text-[11px]">
                      {sv.phoneNum && (
                        <span>
                          <strong className="text-foreground font-medium">Phone:</strong>{" "}
                          <a href={`tel:${sv.phoneNum}`} className="hover:underline">
                            {sv.phoneNum}
                          </a>
                        </span>
                      )}
                      <span>
                        <strong className="text-foreground font-medium">Creation Date:</strong> {createdDateStr}
                      </span>
                      <span>
                        <strong className="text-foreground font-medium">PM Responsible:</strong> {pmName}
                      </span>
                    </div>

                    <div className="flex flex-wrap items-center gap-1 mt-0.5">
                      <span className="text-[11px] text-muted-foreground font-medium">
                        Agents:
                      </span>
                      {agents.length === 0 ? (
                        <span className="text-[11px] text-muted-foreground italic">
                          No agents registered
                        </span>
                      ) : (
                        agents.map((ag, idx) => (
                          <Badge
                            key={ag.id ?? idx}
                            variant="secondary"
                            className="text-[10px] px-1.5 py-0 font-normal"
                          >
                            {ag.name}
                          </Badge>
                        ))
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </CardContent>
        </Card>
      ) : (
        <div className="text-[11px] text-emerald-700 dark:text-emerald-400 flex items-center gap-1.5 px-1 py-1">
          <CheckCircle2 className="w-3.5 h-3.5 shrink-0" />
          <span>No duplicate vendors found with a similar name or phone number.</span>
        </div>
      )}
    </div>
  );
};

export const VendorCreate = () => {
  return (
    <div className="space-y-4 max-w-2xl">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/vendors">Vendors</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Create Vendor</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Create disableBreadcrumb redirect="show">
        <SimpleForm className="max-w-xl">
          <TextInput
            source="name"
            label="Vendor Name"
            validate={required()}
            helperText="Enter the official name of the auditing vendor agency"
          />

          <TextInput
            source="phoneNum"
            label="Phone Number"
            validate={[phoneNumber()]}
            helperText="Contact phone number for the vendor agency (e.g. 10 digits)"
          />

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <NumberInput
              source="dayFee"
              label="Vendor Day Fee (₹)"
              min={0}
              placeholder="e.g. 1500"
              helperText="Fee per day-shift audit"
            />
            <NumberInput
              source="nightFee"
              label="Vendor Night Fee (₹)"
              min={0}
              placeholder="e.g. 1800"
              helperText="Fee per night-shift audit"
            />
          </div>

          {/* Real-time check for similar existing vendors */}
          <SimilarVendorsPanel />

          <div className="space-y-4 pt-2 border-t mt-2">
            <div>
              <h3 className="text-sm font-semibold">Vendor Documents</h3>
              <p className="text-xs text-muted-foreground">
                Upload agreement and commercial documents for this vendor.
              </p>
            </div>
            <FileInput
              source="agreement"
              label="Agreement Document"
              accept={{ "application/pdf": [".pdf"], "image/*": [".jpg", ".jpeg", ".png"] }}
            >
              <FileField source="src" title="title" />
            </FileInput>

            <FileInput
              source="commercial"
              label="Commercial Document"
              accept={{ "application/pdf": [".pdf"], "image/*": [".jpg", ".jpeg", ".png"] }}
            >
              <FileField source="src" title="title" />
            </FileInput>
          </div>

          <div className="pt-2 border-t mt-2">
            <ArrayInput
              source="variables"
              label="Initial Vendor Agents (optional)"
            >
              <SimpleFormIterator
                inline
                getItemLabel={(index) => `Vendor Agent #${index + 1}`}
              >
                <TextInput source="name" label="Agent Name" />
                <TextInput source="phoneNum" label="Phone Number" validate={[phoneNumber()]} />
                <TextInput source="location" label="Location" />
                <TextInput source="email" label="Email" />
              </SimpleFormIterator>
            </ArrayInput>
          </div>
        </SimpleForm>
      </Create>
    </div>
  );
};
