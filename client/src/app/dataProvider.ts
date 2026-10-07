import simpleRestProvider from "ra-data-simple-rest";
import { fetchUtils, type DataProvider } from "ra-core";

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
const createFormData = (data: Record<string, any>): FormData => {
  const formData = new FormData();
  for (const [key, value] of Object.entries(data)) {
    if (value === undefined || value === null) continue;
    if (
      typeof value === "object" &&
      "rawFile" in value &&
      value.rawFile instanceof File
    ) {
      formData.append(key, value.rawFile);
    } else if (value instanceof File || value instanceof Blob) {
      formData.append(key, value);
    } else {
      formData.append(key, String(value));
    }
  }
  return formData;
};

export const dataProvider: DataProvider = {
  ...baseDataProvider,
  create: (resource, params) => {
    if (hasFile(params.data)) {
      const formData = createFormData(params.data);
      return httpClient(`${apiUrl}/${resource}`, {
        method: "POST",
        body: formData,
      }).then(({ json }) => ({ data: json }));
    }
    return baseDataProvider.create(resource, params);
  },
  update: (resource, params) => {
    if (hasFile(params.data)) {
      const formData = createFormData(params.data);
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
