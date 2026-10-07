import { ResourceProps } from "ra-core";
import { Briefcase } from "lucide-react";
import { ClientList } from "./ClientList";
import { ClientCreate } from "./ClientCreate";
import { ClientEdit } from "./ClientEdit";
import { ClientShow } from "./ClientShow";

export const clients: ResourceProps = {
  name: "clients",
  list: ClientList,
  create: ClientCreate,
  edit: ClientEdit,
  show: ClientShow,
  recordRepresentation: "name",
  icon: Briefcase,
  options: { label: "Clients" },
};
