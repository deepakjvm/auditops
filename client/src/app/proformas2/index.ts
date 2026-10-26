import { ResourceProps } from "ra-core";
import { FileSpreadsheet } from "lucide-react";

import { ProformaList2 } from "./ProformaList2";
import { ProformaShow } from "../proformas/ProformaShow";

export const proformas: ResourceProps = {
  name: "proformas",
  list: ProformaList2,
  show: ProformaShow,
  icon: FileSpreadsheet,
  options: { label: "Proforma invoices" },
};

export const proformas2 = proformas;
