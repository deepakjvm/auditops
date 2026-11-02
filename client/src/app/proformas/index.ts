import { ResourceProps } from "ra-core";
import { FileSpreadsheet } from "lucide-react";

import { ProformaList2 } from "../proformas2/ProformaList2";

export const proformas: ResourceProps = {
  name: "proformas",
  list: ProformaList2,
  icon: FileSpreadsheet,
  options: { label: "Proforma invoices" },
};
