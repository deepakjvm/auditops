import { Breadcrumb } from "@/components/admin";
import { Link } from "react-router";
import { useGetOne } from "ra-core";
import type { Client } from "../types";

export interface ClientAuditBreadcrumbProps {
  parentPath: string;
  parentTitle: string;
  clientId: string | number | undefined;
}

export const ClientAuditBreadcrumb = ({
  parentPath,
  parentTitle,
  clientId,
}: ClientAuditBreadcrumbProps) => {
  const numericClientId = clientId !== undefined ? Number(clientId) : undefined;
  const { data: client } = useGetOne<Client>(
    "clients",
    { id: numericClientId },
    { enabled: !!clientId && !isNaN(Number(clientId)) }
  );

  return (
    <Breadcrumb>
      <Breadcrumb.Item>
        <Link to="/">Home</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>
        <Link to={parentPath}>{parentTitle}</Link>
      </Breadcrumb.Item>
      <Breadcrumb.Item>
        <Breadcrumb.PageItem>
          {client?.name ? `Client "${client.name}"` : "Client"}
        </Breadcrumb.PageItem>
      </Breadcrumb.Item>
    </Breadcrumb>
  );
};
