import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useFormContext, useWatch } from "react-hook-form";
import {
  AutocompleteInput,
  Breadcrumb,
  Create,
  FileField,
  FileInput,
  NumberInput,
  ReferenceInput,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { Link, useNavigate } from "react-router";
import { required, useDataProvider, useGetOne, useNotify, usePermissions } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { Download } from "lucide-react";
import { apiUrl } from "../dataProvider";
import { piNumberFormat, positiveNumber, phoneNumber } from "@/lib/validators";
import { AuditsFilePreview } from "./AuditsFilePreview";

const ClientSection = () => {
  const { permissions } = usePermissions();
  const isBusinessHead = permissions === "ROLE_BUSINESS_HEAD";
  const [isNewClient, setIsNewClient] = useState(false);
  const clientId = useWatch({ name: "clientId" });
  const { data: client } = useGetOne(
    "clients",
    { id: clientId },
    { enabled: !!clientId && !isNewClient }
  );
  const { setValue } = useFormContext();
  const prevClientIdRef = useRef<any>(null);

  useEffect(() => {
    if (!isNewClient) {
      if (clientId && client) {
        setValue("client", client.name || "");
        setValue("regionalBizMgr", client.regionalBizMgr || "");
        setValue("rbmNum", client.rbmNum || "");
        prevClientIdRef.current = clientId;
      } else if (!clientId && prevClientIdRef.current) {
        setValue("client", "");
        setValue("regionalBizMgr", "");
        setValue("rbmNum", "");
        prevClientIdRef.current = null;
      }
    }
  }, [client, clientId, isNewClient, setValue]);

  const handleToggleMode = () => {
    if (!isBusinessHead) return;
    const nextMode = !isNewClient;
    setIsNewClient(nextMode);
    setValue("isNewClient", nextMode);
    setValue("clientId", null);
    setValue("client", "");
    setValue("regionalBizMgr", "");
    setValue("rbmNum", "");
    prevClientIdRef.current = null;
  };

  return (
    <div className="flex flex-col gap-4 border-t pt-4">
      <div className="flex items-center justify-between">
        <div className="text-sm font-semibold text-foreground">
          Client Details
        </div>
        {isBusinessHead && (
          <button
            type="button"
            className="text-xs font-medium text-primary hover:underline cursor-pointer"
            onClick={handleToggleMode}
          >
            {isNewClient ? "Select existing client" : "+ Add new client"}
          </button>
        )}
      </div>

      {isNewClient && isBusinessHead ? (
        <TextInput
          source="client"
          label="Client"
          placeholder="Enter new client name"
          validate={required()}
        />
      ) : (
        <ReferenceInput source="clientId" reference="clients">
          <AutocompleteInput
            label="Client"
            validate={required()}
            onCreate={
              isBusinessHead
                ? (filter) => {
                    setIsNewClient(true);
                    setValue("isNewClient", true);
                    setValue("client", filter);
                    setValue("clientId", null);
                    setValue("regionalBizMgr", "");
                    setValue("rbmNum", "");
                    prevClientIdRef.current = null;
                    return { id: "new", name: filter };
                  }
                : undefined
            }
          />
        </ReferenceInput>
      )}

      <TextInput
        source="regionalBizMgr"
        label="Regional business manager (rbm)"
      />
      <TextInput source="rbmNum" label="RBM no." validate={[phoneNumber()]} />
    </div>
  );
};

const AuditsFileSection = ({
  handleDownloadTemplate,
}: {
  handleDownloadTemplate: (e: React.MouseEvent) => void;
}) => {
  const auditsFileValue = useWatch({ name: "auditsFile" });
  const clientId = useWatch({ name: "clientId" });
  const clientName = useWatch({ name: "client" });
  const { setError, clearErrors } = useFormContext();

  const file = useMemo(() => {
    if (!auditsFileValue) return null;
    if (auditsFileValue instanceof File) return auditsFileValue;
    if (
      typeof auditsFileValue === "object" &&
      "rawFile" in auditsFileValue &&
      auditsFileValue.rawFile instanceof File
    ) {
      return auditsFileValue.rawFile;
    }
    if (Array.isArray(auditsFileValue) && auditsFileValue.length > 0) {
      const first = auditsFileValue[0];
      if (first instanceof File) return first;
      if (
        typeof first === "object" &&
        "rawFile" in first &&
        first.rawFile instanceof File
      ) {
        return first.rawFile;
      }
    }
    return null;
  }, [auditsFileValue]);

  const handleValidationChange = useCallback(
    (isValid: boolean | null, errorCount: number) => {
      if (isValid === false && errorCount > 0) {
        setError("auditsFile", {
          type: "manual",
          message: `The uploaded audits file contains ${errorCount} mistake${
            errorCount > 1 ? "s" : ""
          }. Please review the highlighted cells in the table below.`,
        });
      } else {
        clearErrors("auditsFile");
      }
    },
    [setError, clearErrors]
  );

  return (
    <div className="flex flex-col gap-2 w-full border-t pt-4">
      <FileInput
        source="auditsFile"
        label={
          <span className="flex items-center justify-between w-full">
            <span>
              Audits file <span className="text-destructive">*</span>
            </span>
            <span
              role="button"
              tabIndex={0}
              onClick={handleDownloadTemplate}
              className="text-xs font-normal text-primary hover:underline cursor-pointer inline-flex items-center gap-1 normal-case"
            >
              <Download className="h-3.5 w-3.5" />
              Download Excel format
            </span>
          </span>
        }
        validate={required()}
        accept={{
          "application/vnd.ms-excel": [".xls"],
          "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet": [
            ".xlsx",
          ],
        }}
      >
        <FileField source="src" title="title" />
      </FileInput>

      {file && (
        <AuditsFilePreview
          file={file}
          clientId={clientId}
          clientName={clientName}
          onValidationChange={handleValidationChange}
        />
      )}
    </div>
  );
};

export const ProformaCreate = () => {
  const dataProvider = useDataProvider();
  const queryClient = useQueryClient();
  const notify = useNotify();
  const navigate = useNavigate();

  const transform = async (data: any) => {
    const cleanNumber =
      typeof data.number === "string"
        ? data.number.toUpperCase().replace(/[^A-Z0-9]/g, "")
        : data.number;
    let nextData = {
      ...data,
      number: cleanNumber,
    };

    if (nextData.isNewClient && nextData.client) {
      try {
        const res = await dataProvider.create("clients", {
          data: {
            name: nextData.client,
            regionalBizMgr: nextData.regionalBizMgr || "",
            rbmNum: nextData.rbmNum || "",
          },
        });
        return {
          ...nextData,
          clientId: res.data.id,
          client: nextData.client,
        };
      } catch (err) {
        console.error("Error creating client:", err);
        return nextData;
      }
    }
    return nextData;
  };

  const handleDownloadTemplate = async (e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    try {
      const token = localStorage.getItem("token");
      const headers: Record<string, string> = {};
      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }
      const res = await fetch(`${apiUrl}/proformas/audits-template`, { headers });
      if (!res.ok) throw new Error("Failed to download template");
      const blob = await res.blob();
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.setAttribute("download", "audits_template.xlsx");
      document.body.appendChild(link);
      link.click();
      link.parentNode?.removeChild(link);
      window.URL.revokeObjectURL(url);
    } catch (err) {
      console.error("Failed to download audits template:", err);
    }
  };

  return (
    <div>
      <Breadcrumb>
        <Breadcrumb.Item>
          <Link to="/">Home</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Link to="/proformas">Proforma invoices</Link>
        </Breadcrumb.Item>
        <Breadcrumb.Item>
          <Breadcrumb.PageItem>Create PI</Breadcrumb.PageItem>
        </Breadcrumb.Item>
      </Breadcrumb>

      <Create
        disableBreadcrumb
        title="Create proforma invoice"
        redirect={false}
        transform={transform}
        mutationOptions={{
          onSuccess: (data: any) => {
            notify("Proforma invoice created successfully", { type: "info" });
            queryClient.invalidateQueries({ queryKey: ["audits"] });
            queryClient.invalidateQueries({ queryKey: ["audits/unscheduled"] });
            queryClient.invalidateQueries({ queryKey: ["audits/unscheduled/groupedByClient"] });
            queryClient.invalidateQueries({ queryKey: ["audits/unassigned"] });
            queryClient.invalidateQueries({ queryKey: ["audits/unassigned/groupedByClient"] });
            queryClient.invalidateQueries({ queryKey: ["audits/pending"] });
            queryClient.invalidateQueries({ queryKey: ["audits/pending/groupedByClient"] });
            queryClient.invalidateQueries({ queryKey: ["audits/scheduled"] });
            queryClient.invalidateQueries({ queryKey: ["audits/scheduled/groupedByClient"] });
            queryClient.invalidateQueries({ queryKey: ["proformas"] });
            queryClient.invalidateQueries({ queryKey: ["proformas/groupedByClient"] });
            const proformaId = data?.id;
            if (proformaId) {
              navigate(`/proformas/${proformaId}/audits`);
            } else {
              navigate("/proformas");
            }
          },
        }}
      >
      <SimpleForm className="max-w-6xl">
        <TextInput
          source="number"
          label="PI No."
          validate={[required(), piNumberFormat()]}
        />
        <NumberInput source="amount" helperText="PI Amount after GST" label="PI Amount" validate={[required(), positiveNumber()]} />
        <ClientSection />
        <FileInput
          source="invoiceDocument"
          label="PI Document"
        >
          <FileField source="src" title="title" />
        </FileInput>
        <FileInput
          source="purchaseOrderDocument"
          label="Purchase Order Document"
        >
          <FileField source="src" title="title" />
        </FileInput>
        <AuditsFileSection handleDownloadTemplate={handleDownloadTemplate} />
      </SimpleForm>
    </Create>
  </div>
);
};
