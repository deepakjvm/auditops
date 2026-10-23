import { ResourceProps } from "ra-core";
import { FreelancerList } from "./FreelancerList";
import { FreelancerCreate } from "./FreelancerCreate";
import { FreelancerEdit } from "./FreelancerEdit";
import { UserCheck } from "lucide-react";

export const freelancers: ResourceProps = {
  name: "freelancers",
  list: FreelancerList,
  create: FreelancerCreate,
  edit: FreelancerEdit,
  recordRepresentation: "name",
  icon: UserCheck,
  options: { label: "Freelancers" },
};
