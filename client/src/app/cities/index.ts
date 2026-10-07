import { ResourceProps } from "ra-core";
import { Building2 } from "lucide-react";
import { CityList } from "./CityList";
import { CityCreate } from "./CityCreate";
import { CityEdit } from "./CityEdit";

export const cities: ResourceProps = {
  name: "cities",
  list: CityList,
  create: CityCreate,
  edit: CityEdit,
  recordRepresentation: "name",
  icon: Building2,
  options: { label: "Cities" },
};
