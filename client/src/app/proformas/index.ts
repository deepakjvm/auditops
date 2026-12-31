import { ResourceProps } from "ra-core";
import { FileSpreadsheet } from "lucide-react";

import { ProformaList } from "./ProformaList";

export const proformas: ResourceProps = {
  name: "proformas",
  list: ProformaList,
  icon: FileSpreadsheet,
  options: { label: "Proforma invoices" },
};
