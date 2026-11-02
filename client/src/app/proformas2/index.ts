import { ResourceProps } from "ra-core";
import { FileSpreadsheet } from "lucide-react";

import { ProformaList2 } from "./ProformaList2";

export const proformas: ResourceProps = {
  name: "proformas",
  list: ProformaList2,
  icon: FileSpreadsheet,
  options: { label: "Proforma invoices" },
};

export const proformas2 = proformas;
