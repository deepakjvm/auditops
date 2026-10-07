import { ResourceProps } from "ra-core";
import { FileText } from "lucide-react";

import { ProformaCreate } from "./ProformaCreate";
import { ProformaList } from "./ProformaList";
import { ProformaShow } from "./ProformaShow";

export const proformas: ResourceProps = {
  name: "proformas",
  list: ProformaList,
  create: ProformaCreate,
  show: ProformaShow,
  icon: FileText,
  options: { label: "Proforma invoices" }
};
