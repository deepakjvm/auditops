import { ResourceProps } from "ra-core";
import { ProjectManagerList } from "./ProjectManagerList";
import { ProjectManagerEdit } from "./ProjectManagerEdit";
import { ProjectManagerCreate } from "./ProjectManagerCreate";
import { Briefcase } from "lucide-react";

export const projectManagers: ResourceProps = {
  name: "project-managers",
  list: ProjectManagerList,
  edit: ProjectManagerEdit,
  create: ProjectManagerCreate,
  recordRepresentation: "name",
  icon: Briefcase,
  options: { label: "Project Managers" },
};
