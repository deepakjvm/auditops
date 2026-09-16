import { ResourceProps } from "ra-core";
import { VendorList } from "./VendorList";
import { VendorEdit } from "./VendorEdit";
import { VendorCreate } from "./VendorCreate";
import { VendorShow } from "./VendorShow";
import { Store } from "lucide-react";

export const vendors: ResourceProps = {
  name: "vendors",
  list: VendorList,
  show: VendorShow,
  edit: VendorEdit,
  create: VendorCreate,
  recordRepresentation: "name",
  icon: Store,
};
