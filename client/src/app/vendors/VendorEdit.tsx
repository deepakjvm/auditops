import {
  Breadcrumb,
  Edit,
  SimpleForm,
  TextInput,
  FileInput,
  FileField,
} from "@/components/admin";
import { Link, useParams } from "react-router";
import { required, useRecordContext } from "ra-core";
import { VariableManager } from "./VariableManager";
import { FileText, ExternalLink } from "lucide-react";
import { Button } from "@/components/ui/button";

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
  return (
    <SimpleForm className="max-w-xl space-y-4">
      <TextInput source="name" label="Vendor Name" validate={required()} />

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
    </SimpleForm>
  );
};

export const VendorEdit = () => {
  const { id } = useParams();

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

      {id && <VariableManager vendorId={id} />}
    </div>
  );
};
