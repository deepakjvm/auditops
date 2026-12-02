import type { City } from "@/app/types";

type AuditLike = {
  hotel?: {
    oyoName?: string | null;
    name?: string | null;
    code?: string | null;
    phone?: string | null;
    address?: {
      fullAddress?: string | null;
      city?: Partial<City> | null;
    } | null;
  } | null;
  store?: {
    name?: string | null;
    code?: string | null;
    address?: string | null;
    phoneNum?: string | null;
    city?: Partial<City> | null;
    brand?: {
      name?: string | null;
      client?: {
        name?: string | null;
      } | null;
    } | null;
  } | null;
  city?: Partial<City> | null;
  proforma?: {
    client?: {
      name?: string | null;
    } | null;
  } | null;
  isOyo?: boolean | null;
  [key: string]: any;
};

export const isOyoAuditRecord = (
  audit: AuditLike | null | undefined,
  fallbackIsOyo = false
): boolean =>
  Boolean(
    fallbackIsOyo ||
      audit?.hotel != null ||
      audit?.isOyo ||
      audit?.store?.brand?.client?.name?.trim().toLowerCase() === "oyo" ||
      audit?.proforma?.client?.name?.trim().toLowerCase() === "oyo"
  );

export const getAuditLocationName = (audit: AuditLike | null | undefined): string =>
  audit?.hotel?.oyoName || audit?.hotel?.name || audit?.store?.name || "";

export const getAuditLocationCode = (audit: AuditLike | null | undefined): string =>
  audit?.hotel?.code || audit?.store?.code || "";

export const getAuditCity = (audit: AuditLike | null | undefined): City | undefined =>
  (audit?.hotel?.address?.city || audit?.store?.city || audit?.city || undefined) as
    | City
    | undefined;

export const getAuditCityName = (audit: AuditLike | null | undefined): string =>
  getAuditCity(audit)?.name || "";

export const getAuditAddressText = (audit: AuditLike | null | undefined): string =>
  audit?.hotel?.address?.fullAddress || audit?.store?.address || "";

export const getAuditPhone = (audit: AuditLike | null | undefined): string =>
  audit?.hotel?.phone || audit?.store?.phoneNum || "";

export const getAuditClientName = (audit: AuditLike | null | undefined): string =>
  audit?.hotel
    ? "Oyo"
    : audit?.store?.brand?.client?.name || audit?.proforma?.client?.name || "";

export const getAuditBrandName = (audit: AuditLike | null | undefined): string =>
  audit?.hotel ? "Oyo" : audit?.store?.brand?.name || "";
