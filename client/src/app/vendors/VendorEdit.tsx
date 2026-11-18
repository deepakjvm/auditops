import { useState } from "react";
import {
  Breadcrumb,
  Edit,
  SelectInput,
  SimpleForm,
  TextInput,
  NumberInput,
  FileInput,
  FileField,
} from "@/components/admin";
import { Confirm } from "@/components/admin/confirm";
import { Link, useParams, useNavigate } from "react-router";
import { required, useRecordContext, useDataProvider, useNotify, usePermissions, useGetOne } from "ra-core";
import { phoneNumber } from "@/lib/validators";
import { VariableManager } from "./VariableManager";
import { FileText, ExternalLink, Trash2, Ban } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";

const ExistingDocumentCard = ({
  title,
  url,
}: {
  title: string;
  url?: string;
}) => {
  if (!url) return null;
  const fileName = url.split("/").pop() || "document.pdf";
  return (
    <div className="flex items-center justify-between p-3 rounded-lg border bg-secondary/30 mb-2">
      <div className="flex items-center gap-2 overflow-hidden">
        <FileText className="w-4 h-4 text-primary shrink-0" />
        <span className="text-xs font-medium truncate">
          {title}: {fileName}
        </span>
      </div>
      <Button variant="outline" size="sm" asChild className="h-7 text-xs">
        <a
          href={url}
          target="_blank"
          rel="noopener noreferrer"
          className="flex items-center gap-1"
        >
          <ExternalLink className="w-3 h-3" />
          View
        </a>
      </Button>
    </div>
  );
};

const VendorEditForm = () => {
  const record = useRecordContext();
  const dataProvider = useDataProvider();
  const notify = useNotify();
  const navigate = useNavigate();
  const { permissions } = usePermissions();
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";

  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false);
  const [isDeleting, setIsDeleting] = useState(false);

  const createdDateStr = record?.createdAt
    ? new Date(record.createdAt).toLocaleDateString("en-IN", {
        day: "numeric",
        month: "short",
        year: "numeric",
      })
    : null;

  const lastUsedStr = record?.lastUsedForAuditingDate
    ? new Date(record.lastUsedForAuditingDate).toLocaleDateString("en-IN", {
        day: "numeric",
        month: "short",
        year: "numeric",
      })
    : "Never";

  const handleDelete = async () => {
    if (!record) return;
    setIsDeleting(true);
    try {
      await dataProvider.delete("vendors", {
        id: record.id,
        previousData: record,
      });
      notify("Vendor deleted successfully", { type: "info" });
      navigate("/vendors");
    } catch (err: unknown) {
      const errorObj = err as { message?: string; body?: { message?: string } };
      const msg =
        errorObj?.message || errorObj?.body?.message || "Cannot delete vendor";
      notify(msg, { type: "warning" });
    } finally {
      setIsDeleting(false);
      setDeleteConfirmOpen(false);
    }
  };

  return (
    <>
      <SimpleForm className="max-w-xl space-y-4">
        {/* Metadata info */}
        {(createdDateStr || record?.createdByName || record?.lastUsedForAuditingDate || record?.phoneNum) && (
          <div className="p-3 bg-muted/40 rounded-lg border text-xs flex flex-wrap items-center gap-x-6 gap-y-1.5 text-muted-foreground">
            {record?.phoneNum && (
              <span>
                <strong className="text-foreground">Phone:</strong>{" "}
                <a href={`tel:${record.phoneNum}`} className="hover:underline">
                  {record.phoneNum}
                </a>
              </span>
            )}
            {createdDateStr && (
              <span>
                <strong className="text-foreground">Created:</strong> {createdDateStr}
              </span>
            )}
            {(record?.createdByName || record?.createdByEmail) && (
              <span>
                <strong className="text-foreground">PM Responsible:</strong>{" "}
                {record.createdByName || record.createdByEmail}
              </span>
            )}
            <span>
              <strong className="text-foreground">Last Used:</strong> {lastUsedStr}
            </span>
          </div>
        )}

        <TextInput source="name" label="Vendor Name" validate={required()} />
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

        {isBusinessHead && (
          <div className="flex flex-col gap-1.5">
            <SelectInput
              source="active"
              label="Status"
              choices={[
                { id: true, name: "Active" },
                {
                  id: false,
                  name: record?.hasOngoingAudits
                    ? "Inactive (Cannot deactivate: assigned to ongoing audits)"
                    : "Inactive",
                  disabled: !!record?.hasOngoingAudits,
                },
              ]}
            />
            {record?.hasOngoingAudits && (
              <span className="text-xs text-amber-600 dark:text-amber-400">
                This vendor is assigned to ongoing audits and cannot be marked inactive.
              </span>
            )}
          </div>
        )}

        <div className="pt-2 border-t space-y-4">
          <div>
            <h3 className="text-sm font-semibold mb-2">Agreement Document</h3>
            {record?.agreementUrl && (
              <ExistingDocumentCard
                title="Current Agreement"
                url={record.agreementUrl}
              />
            )}
            <FileInput
              source="agreement"
              label={
                record?.agreementUrl
                  ? "Upload New Agreement (replaces current)"
                  : "Agreement Document"
              }
              accept={{ "application/pdf": [".pdf"], "image/*": [".jpg", ".jpeg", ".png"] }}
            >
              <FileField source="src" title="title" />
            </FileInput>
          </div>

          <div className="pt-2 border-t">
            <h3 className="text-sm font-semibold mb-2">Commercial Document</h3>
            {record?.commercialUrl && (
              <ExistingDocumentCard
                title="Current Commercial"
                url={record.commercialUrl}
              />
            )}
            <FileInput
              source="commercial"
              label={
                record?.commercialUrl
                  ? "Upload New Commercial (replaces current)"
                  : "Commercial Document"
              }
              accept={{ "application/pdf": [".pdf"], "image/*": [".jpg", ".jpeg", ".png"] }}
            >
              <FileField source="src" title="title" />
            </FileInput>
          </div>
        </div>

        {/* Delete vendor action */}
        <div className="pt-4 border-t flex items-center justify-between">
          <span className="text-xs text-muted-foreground">
            {record?.hasCompletedAudits
              ? "This vendor has agents who have completed audits and cannot be deleted."
              : "Delete this vendor and all associated agents."}
          </span>

          {record?.hasCompletedAudits ? (
            <Tooltip>
              <TooltipTrigger asChild>
                <span className="inline-flex">
                  <Button variant="outline" size="sm" disabled className="gap-1.5 opacity-50">
                    <Ban className="w-3.5 h-3.5" />
                    Cannot Delete
                  </Button>
                </span>
              </TooltipTrigger>
              <TooltipContent side="top">
                <p className="text-xs">
                  Cannot delete vendor whose agents have completed audits.
                </p>
              </TooltipContent>
            </Tooltip>
          ) : (
            <Button
              type="button"
              variant="destructive"
              size="sm"
              onClick={() => setDeleteConfirmOpen(true)}
              className="gap-1.5"
            >
              <Trash2 className="w-3.5 h-3.5" />
              Delete Vendor
            </Button>
          )}
        </div>
      </SimpleForm>

      <Confirm
        isOpen={deleteConfirmOpen}
        loading={isDeleting}
        title="Delete Vendor"
        content={`Are you sure you want to delete vendor "${record?.name}"? All associated vendor agents will also be deleted. This action cannot be undone.`}
        onConfirm={handleDelete}
        onClose={() => setDeleteConfirmOpen(false)}
      />
    </>
  );
};

export const VendorEdit = () => {
  const { id } = useParams();
  const { data: vendorRecord } = useGetOne("vendors", { id: id! }, { enabled: !!id });

  return (
    <div className="space-y-6 max-w-4xl">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/vendors">Vendors</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Edit Vendor</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Edit id={id} disableBreadcrumb>
        <VendorEditForm />
      </Edit>

      {id && (
        <VariableManager
          vendorId={id}
          vendorName={vendorRecord?.name}
          vendorPhone={vendorRecord?.phoneNum}
        />
      )}
    </div>
  );
};
