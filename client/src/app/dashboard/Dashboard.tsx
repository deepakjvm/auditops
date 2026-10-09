import { usePermissions } from "ra-core";
import { Loading } from "@/components/admin/loading";
import { ShieldAlert } from "lucide-react";
import { AdminDashboard } from "../admin";
import { AuditorDashboard } from "../auditor";
import { PmDashboard } from "./PmDashboard";

export const Dashboard = () => {
  const { permissions, isPending } = usePermissions();

  if (isPending) {
    return <Loading />;
  }

  if (permissions === "ROLE_ADMIN") {
    return <AdminDashboard />;
  }

  if (permissions === "ROLE_AUDITOR") {
    return <AuditorDashboard />;
  }

  if (permissions === "ROLE_PROJECT_MANAGER") {
    return <PmDashboard />;
  }

  return (
    <div className="flex min-h-[50vh] flex-1 flex-col items-center justify-center gap-3 text-center">
      <ShieldAlert className="h-16 w-16 text-muted-foreground" />
      <h2 className="text-xl font-semibold text-foreground">Access Denied</h2>
      <p className="max-w-md text-sm text-muted-foreground">
        You do not have permission to view this dashboard. Please contact an administrator if you believe this is an error.
      </p>
    </div>
  );
};

export default Dashboard;
