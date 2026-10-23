import { useMemo } from "react";
import {
  Breadcrumb,
  Create,
  SimpleForm,
  TextInput,
  NumberInput,
} from "@/components/admin";
import { Link } from "react-router";
import { required, email, useGetList } from "ra-core";
import { useWatch } from "react-hook-form";
import { phoneNumber } from "@/lib/validators";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { AlertTriangle, ExternalLink, CheckCircle2 } from "lucide-react";
import { Freelancer } from "../types";

const SimilarFreelancersPanel = () => {
  const enteredName = useWatch({ name: "name" });
  const enteredPhone = useWatch({ name: "phoneNum" });

  const { data: allFreelancers } = useGetList<Freelancer>("freelancers", {
    pagination: { page: 1, perPage: 200 },
    sort: { field: "name", order: "ASC" },
  });

  const queryName = (enteredName || "").trim().toLowerCase();
  const queryPhoneDigits = (enteredPhone || "").replace(/\D/g, "");

  const similarFreelancers = useMemo(() => {
    if (!allFreelancers) return [];
    const hasNameQuery = queryName.length >= 2;
    const hasPhoneQuery = queryPhoneDigits.length >= 4;

    if (!hasNameQuery && !hasPhoneQuery) return [];

    const queryTokens = queryName.split(/\s+/).filter((t: string) => t.length >= 2);

    return allFreelancers.filter((fl) => {
      // 1. Phone match
      if (hasPhoneQuery && fl.phoneNum) {
        const flDigits = fl.phoneNum.replace(/\D/g, "");
        if (flDigits.includes(queryPhoneDigits) || queryPhoneDigits.includes(flDigits)) {
          return true;
        }
      }
      // 2. Name match
      if (hasNameQuery) {
        const flName = (fl.name || "").toLowerCase();
        if (flName.includes(queryName) || queryName.includes(flName)) return true;
        if (
          queryTokens.some(
            (token: string) => token.length >= 3 && flName.includes(token)
          )
        ) {
          return true;
        }
      }
      return false;
    });
  }, [queryName, queryPhoneDigits, allFreelancers]);

  if ((!queryName || queryName.length < 2) && queryPhoneDigits.length < 4) {
    return null;
  }

  return (
    <div className="w-full my-2">
      {similarFreelancers.length > 0 ? (
        <Card className="border-amber-300 bg-amber-50/60 dark:bg-amber-950/20 shadow-xs">
          <CardHeader className="py-2.5 px-3">
            <div className="flex items-center gap-2 text-amber-800 dark:text-amber-200">
              <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0" />
              <CardTitle className="text-xs font-semibold">
                Similar Freelancers Already Exist ({similarFreelancers.length})
              </CardTitle>
            </div>
            <CardDescription className="text-[11px] text-amber-700 dark:text-amber-300">
              Please review existing freelancers below to avoid registering a duplicate:
            </CardDescription>
          </CardHeader>
          <CardContent className="px-3 pb-3 pt-0">
            <div className="space-y-2 max-h-60 overflow-y-auto pr-1">
              {similarFreelancers.map((sf) => {
                const createdDateStr = sf.createdAt
                  ? new Date(sf.createdAt).toLocaleDateString("en-IN", {
                      day: "numeric",
                      month: "short",
                      year: "numeric",
                    })
                  : "-";
                const pmName =
                  sf.createdByName || sf.createdByEmail || "Not recorded";

                return (
                  <div
                    key={sf.id}
                    className="p-2.5 rounded-md border border-amber-200/90 bg-background flex flex-col gap-1.5 text-xs shadow-xs"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <span className="font-semibold text-foreground text-sm">
                          {sf.name}
                        </span>
                        <span className="text-xs text-muted-foreground font-mono">
                          {sf.phoneNum}
                        </span>
                      </div>
                      <Button
                        variant="outline"
                        size="sm"
                        asChild
                        className="h-6 text-[11px] px-2"
                      >
                        <Link to={`/freelancers/${sf.id}`} target="_blank">
                          Edit Freelancer
                          <ExternalLink className="w-3 h-3 ml-1" />
                        </Link>
                      </Button>
                    </div>

                    <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-muted-foreground text-[11px]">
                      {sf.location && (
                        <span>
                          <strong className="text-foreground font-medium">Location:</strong> {sf.location}
                        </span>
                      )}
                      <span>
                        <strong className="text-foreground font-medium">Fee:</strong> ₹{sf.fee}
                      </span>
                      <span>
                        <strong className="text-foreground font-medium">Creation Date:</strong> {createdDateStr}
                      </span>
                      <span>
                        <strong className="text-foreground font-medium">PM Responsible:</strong> {pmName}
                      </span>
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
          <span>No duplicate freelancers found with this name or phone number.</span>
        </div>
      )}
    </div>
  );
};

export const FreelancerCreate = () => {
  return (
    <div className="space-y-4 max-w-2xl">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/freelancers">Freelancers</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Create Freelancer</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Create disableBreadcrumb redirect="list">
        <SimpleForm className="max-w-xl space-y-3">
          <TextInput
            source="name"
            label="Auditor Name"
            validate={required()}
            placeholder="e.g. Rahul Sharma"
          />

          <TextInput
            source="phoneNum"
            label="Phone Number"
            validate={[required(), phoneNumber()]}
            placeholder="e.g. 9876543210"
          />

          {/* Real-time check for similar existing freelancers */}
          <SimilarFreelancersPanel />

          <NumberInput
            source="fee"
            label="Audit Fee (₹)"
            validate={required()}
            min={0}
            placeholder="e.g. 1500"
            helperText="Mandatory remuneration fee per audit completed"
          />

          <TextInput
            source="location"
            label="Location"
            placeholder="e.g. Mumbai, Andheri East"
          />

          <TextInput
            source="email"
            label="Email Address"
            validate={email()}
            placeholder="e.g. rahul@example.com"
          />
        </SimpleForm>
      </Create>
    </div>
  );
};
