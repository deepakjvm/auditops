import { ResourceProps } from "ra-core";
import { FileSpreadsheet } from "lucide-react";

import { ProformaList2 } from "../proformas2/ProformaList2";
import { ProformaShow } from "./ProformaShow";

export const proformas: ResourceProps = {
  name: "proformas",
  list: ProformaList2,
  show: ProformaShow,
  icon: FileSpreadsheet,
  options: { label: "Proforma invoices" },
};
