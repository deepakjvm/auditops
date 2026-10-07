import { useEffect, useRef, useState } from "react";
import { useFormContext, useWatch } from "react-hook-form";
import {
  AutocompleteInput,
  Breadcrumb,
  Create,
  FileField,
  FileInput,
  ImageField,
  NumberInput,
  ReferenceInput,
  SimpleForm,
  TextInput,
} from "@/components/admin";
import { Link } from "react-router";
import { required, useDataProvider, useGetOne } from "ra-core";
import { useQueryClient } from "@tanstack/react-query";
import { Download } from "lucide-react";
import { apiUrl } from "../dataProvider";
import { piNumberFormat, positiveNumber, phoneNumber } from "@/lib/validators";

const ClientSection = () => {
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
        <button
          type="button"
          className="text-xs font-medium text-primary hover:underline cursor-pointer"
          onClick={handleToggleMode}
        >
          {isNewClient ? "Select existing client" : "+ Add new client"}
        </button>
      </div>

      {isNewClient ? (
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
            onCreate={(filter) => {
              setIsNewClient(true);
              setValue("isNewClient", true);
              setValue("client", filter);
              setValue("clientId", null);
              setValue("regionalBizMgr", "");
              setValue("rbmNum", "");
              prevClientIdRef.current = null;
              return { id: "new", name: filter };
            }}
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

export const ProformaCreate = () => {
  const dataProvider = useDataProvider();
  const queryClient = useQueryClient();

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
        redirect="list"
        transform={transform}
        mutationOptions={{
          onSuccess: () => {
            queryClient.invalidateQueries({ queryKey: ["audits/pending"] });
            queryClient.invalidateQueries({ queryKey: ["audits/pending/groupedByClient"] });
            queryClient.invalidateQueries({ queryKey: ["audits/scheduled"] });
            queryClient.invalidateQueries({ queryKey: ["audits/scheduled/groupedByClient"] });
            queryClient.invalidateQueries({ queryKey: ["proformas"] });
            queryClient.invalidateQueries({ queryKey: ["proformas/groupedByClient"] });
          },
        }}
      >
      <SimpleForm>
        <TextInput
          source="number"
          label="PI No."
          validate={[required(), piNumberFormat()]}
        />
        <NumberInput source="amount" label="PI Amount" validate={[required(), positiveNumber()]} />
        <ClientSection />
        <FileInput
          source="invoiceDocument"
          label="Invoice Document"
          accept={{
            "image/*": [".png", ".jpg", ".jpeg", ".gif", ".webp"],
          }}
        >
          <ImageField
            source="src"
            title="title"
            className="[&_img]:h-24 [&_img]:w-24 [&_img]:rounded-md [&_img]:object-cover"
          />
        </FileInput>
        <FileInput
          source="purchaseOrderDocument"
          label="Purchase Order Document"
        >
          <FileField source="src" title="title" />
        </FileInput>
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
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet":
              [".xlsx"],
          }}
        >
          <FileField source="src" title="title" />
        </FileInput>
      </SimpleForm>
    </Create>
  </div>
);
};
