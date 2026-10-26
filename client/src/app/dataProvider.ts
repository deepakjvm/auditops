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

const normalizeResource = (resource: string): string => {
  if (resource === "proformas2") return "proformas";
  if (resource === "audits2") return "audits";
  if (resource === "billing") return "audits/billing";
  return resource;
};

export const dataProvider: DataProvider = {
  ...baseDataProvider,
  getList: (resource, params) =>
    baseDataProvider.getList(normalizeResource(resource), params),
  getOne: (resource, params) =>
    baseDataProvider.getOne(normalizeResource(resource), params),
  getMany: (resource, params) =>
    baseDataProvider.getMany(normalizeResource(resource), params),
  getManyReference: (resource, params) =>
    baseDataProvider.getManyReference(normalizeResource(resource), params),
  delete: (resource, params) =>
    baseDataProvider.delete(normalizeResource(resource), params),
  deleteMany: (resource, params) =>
    baseDataProvider.deleteMany(normalizeResource(resource), params),
  create: async (resource, params) => {
    const res = normalizeResource(resource);
    if (hasFile(params.data)) {
      const formData = await createFormData(params.data);
      return httpClient(`${apiUrl}/${res}`, {
        method: "POST",
        body: formData,
      }).then(({ json }) => ({ data: json }));
    }
    return baseDataProvider.create(res, params);
  },
  update: async (resource, params) => {
    const res = normalizeResource(resource);
    if (hasFile(params.data)) {
      const formData = await createFormData(params.data);
      return httpClient(`${apiUrl}/${res}/${encodeURIComponent(params.id)}`, {
        method: "PUT",
        body: formData,
      }).then(({ json }) => ({ data: json }));
    }
    return baseDataProvider.update(res, params);
  },
  updateMany: (resource, params) => {
    const res = normalizeResource(resource);
    if (
      (res === "audits/scheduled" ||
        res === "audits/unassigned" ||
        res === "audits/assigned") &&
      !hasFile(params.data)
    ) {
      return httpClient(`${apiUrl}/${res}/bulk-assign`, {
        method: "PUT",
        body: JSON.stringify({ auditIds: params.ids, ids: params.ids, ...params.data }),
      }).then(() => ({ data: params.ids }));
    }
    return baseDataProvider.updateMany(res, params);
  },
};
