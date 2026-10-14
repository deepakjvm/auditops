import simpleRestProvider from "ra-data-simple-rest";
import { fetchUtils, type DataProvider } from "ra-core";
import {
  compressImageIfNeeded,
  isPdfFile,
  MAX_FILE_UPLOAD_SIZE_BYTES,
} from "@/lib/imageCompression";
import { toast } from "sonner";

export const getContextPath = (): string => {
  if (typeof window !== "undefined" && window.location?.pathname) {
    return window.location.pathname.replace(/\/+$/, "");
  }
  return "";
};

export const apiUrl =
  (import.meta.env.VITE_API_URL as string | undefined)?.replace(/\/+$/, "") ||
  (import.meta.env.DEV || (typeof process !== "undefined" && process.env?.NODE_ENV === "development")
    ? "http://localhost:8081/api"
    : `${getContextPath()}/api`);

export const httpClient = (url: string, options: fetchUtils.Options = {}) => {
  const token = localStorage.getItem("token");
  const headers =
    options.headers instanceof Headers
      ? options.headers
      : new Headers(options.headers || {});

  if (!headers.has("Accept")) {
    headers.set("Accept", "application/json");
  }
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }
  if (options.body instanceof FormData) {
    headers.delete("Content-Type");
  }
  return fetchUtils.fetchJson(url, { ...options, headers });
};

const baseDataProvider = simpleRestProvider(apiUrl, httpClient);

const hasFile = (obj: unknown): boolean => {
  if (!obj || typeof obj !== "object") return false;
  return Object.values(obj).some(
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    (value: any) =>
      value instanceof File ||
      value instanceof Blob ||
      (value &&
        typeof value === "object" &&
        "rawFile" in value &&
        value.rawFile instanceof File)
  );
};

// eslint-disable-next-line @typescript-eslint/no-explicit-any
const createFormData = async (data: Record<string, any>): Promise<FormData> => {
  const formData = new FormData();
  for (const [key, value] of Object.entries(data)) {
    if (value === undefined || value === null) continue;
    const rawFile =
      typeof value === "object" && "rawFile" in value && value.rawFile instanceof File
        ? value.rawFile
        : value instanceof File
          ? value
          : null;

    if (rawFile && isPdfFile(rawFile) && rawFile.size > MAX_FILE_UPLOAD_SIZE_BYTES) {
      const sizeMb = (rawFile.size / (1024 * 1024)).toFixed(1);
      toast.warning(
        `PDF file "${rawFile.name}" exceeds the 5 MB limit (${sizeMb} MB). Please upload a PDF under 5 MB.`
      );
      throw new Error(`PDF file "${rawFile.name}" exceeds the 5 MB limit.`);
    }

    if (rawFile) {
      const fileToUpload = await compressImageIfNeeded(rawFile);
      formData.append(key, fileToUpload);
    } else if (value instanceof Blob) {
      formData.append(key, value);
    } else if (typeof value === "object") {
      formData.append(key, JSON.stringify(value));
    } else {
      formData.append(key, String(value));
    }
  }
  return formData;
};

export const dataProvider: DataProvider = {
  ...baseDataProvider,
  create: async (resource, params) => {
    if (hasFile(params.data)) {
      const formData = await createFormData(params.data);
      return httpClient(`${apiUrl}/${resource}`, {
        method: "POST",
        body: formData,
      }).then(({ json }) => ({ data: json }));
    }
    return baseDataProvider.create(resource, params);
  },
  update: async (resource, params) => {
    if (hasFile(params.data)) {
      const formData = await createFormData(params.data);
      return httpClient(`${apiUrl}/${resource}/${encodeURIComponent(params.id)}`, {
        method: "PUT",
        body: formData,
      }).then(({ json }) => ({ data: json }));
    }
    return baseDataProvider.update(resource, params);
  },
  updateMany: (resource, params) => {
    if (
      (resource === "audits/scheduled" || resource === "audits/assigned") &&
      !hasFile(params.data)
    ) {
      return httpClient(`${apiUrl}/${resource}/bulk-assign`, {
        method: "PUT",
        body: JSON.stringify({ auditIds: params.ids, ids: params.ids, ...params.data }),
      }).then(() => ({ data: params.ids }));
    }
    return baseDataProvider.updateMany(resource, params);
  },
};
