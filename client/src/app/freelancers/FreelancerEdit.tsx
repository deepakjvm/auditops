import { useState } from "react";
import {
  Breadcrumb,
  Edit,
  SelectInput,
  SimpleForm,
  TextInput,
  NumberInput,
} from "@/components/admin";
import { Confirm } from "@/components/admin/confirm";
import { Link, useParams, useNavigate } from "react-router";
import { required, email, useRecordContext, useDataProvider, useNotify, usePermissions } from "ra-core";
import { phoneNumber } from "@/lib/validators";
import { Button } from "@/components/ui/button";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip";
import { Trash2, Ban } from "lucide-react";

const FreelancerEditForm = () => {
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

  const handleDelete = async () => {
    if (!record) return;
    setIsDeleting(true);
    try {
      await dataProvider.delete("freelancers", {
        id: record.id,
        previousData: record,
      });
      notify("Freelancer deleted successfully", { type: "info" });
      navigate("/freelancers");
    } catch (err: unknown) {
      const errorObj = err as { message?: string; body?: { message?: string } };
      const msg =
        errorObj?.message || errorObj?.body?.message || "Cannot delete freelancer";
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
        {(createdDateStr || record?.createdByName) && (
          <div className="p-3 bg-muted/40 rounded-lg border text-xs flex flex-wrap items-center gap-x-6 gap-y-1.5 text-muted-foreground">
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
              <strong className="text-foreground">Audits:</strong>{" "}
              {record?.hasCompletedAudits ? "Completed Audits" : "None"}
            </span>
          </div>
        )}

        <TextInput
          source="name"
          label="Auditor Name"
          validate={required()}
        />

        <TextInput
          source="phoneNum"
          label="Phone Number"
          validate={[required(), phoneNumber()]}
        />

        <NumberInput
          source="fee"
          label="Audit Fee (₹)"
          validate={required()}
          min={0}
        />

        <TextInput
          source="location"
          label="Location"
        />

        <TextInput
          source="email"
          label="Email Address"
          validate={email()}
        />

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
                This freelancer is assigned to ongoing audits and cannot be marked inactive.
              </span>
            )}
          </div>
        )}

        {/* Delete action */}
        <div className="pt-4 border-t flex items-center justify-between">
          <span className="text-xs text-muted-foreground">
            {record?.hasCompletedAudits
              ? "This freelancer has completed audits and cannot be deleted."
              : "Permanently delete this freelance auditor."}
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
                  Cannot delete freelancer who has completed audits.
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
              Delete Freelancer
            </Button>
          )}
        </div>
      </SimpleForm>

      <Confirm
        isOpen={deleteConfirmOpen}
        loading={isDeleting}
        title="Delete Freelancer"
        content={`Are you sure you want to delete freelancer "${record?.name}"? This action cannot be undone.`}
        onConfirm={handleDelete}
        onClose={() => setDeleteConfirmOpen(false)}
      />
    </>
  );
};

export const FreelancerEdit = () => {
  const { id } = useParams();

  return (
    <div className="space-y-6 max-w-4xl">
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/freelancers">Freelancers</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Edit Freelancer</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Edit id={id} disableBreadcrumb>
        <FreelancerEditForm />
      </Edit>
    </div>
  );
};
