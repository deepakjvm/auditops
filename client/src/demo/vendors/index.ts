import { ResourceProps } from "ra-core";
import { VendorList } from "./VendorList";
import { VendorEdit } from "./VendorEdit";
import { VendorCreate } from "./VendorCreate";
import { Store } from "lucide-react";

export const vendors: ResourceProps = {
  name: "vendors",
  list: VendorList,
  edit: VendorEdit,
  create: VendorCreate,
  recordRepresentation: (record) => record.name,
  icon: Store
};
