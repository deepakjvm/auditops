import { useQuery } from "@tanstack/react-query";
import { Translate, usePermissions } from "ra-core";
import { Navigate } from "react-router";
import { Breadcrumb, BreadcrumbPage } from "@/components/admin";

import { apiUrl, httpClient } from "../dataProvider";

import PendingAudits from "./PendingAudits";
import AssignedAudits from "./AssignedAudits";
import TodaysAudits from "./TodaysAudits";
import AuditsThisWeek from "./AuditsThisWeek";
import CompletedAudits from "./CompletedAudits";
import UnassignedAudits from "./UnassignedAudits";
import AuditStatusChart from "./AuditStatusChart";
import UpcomingAudits from "./UpcomingAudits";
import AuditsByCity from "./AuditsByCity";
import AuditsByClient from "./AuditsByClient";
import EmployeeWorkload from "./EmployeeWorkload";
import VendorWorkload from "./VendorWorkload";
import NeedsAttention from "./NeedsAttention";

export const Dashboard = () => {
  const { permissions, isPending: isPermissionsPending } = usePermissions();

  const isPm = !isPermissionsPending && permissions !== "ROLE_ADMIN";

  const pendingQry = useQuery({
    queryKey: ["pendingCnt"],
    enabled: isPm,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/pending/count`);
      return json;
    },
  });
  const assignedQry = useQuery({
    queryKey: ["assignedCnt"],
    enabled: isPm,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/assigned/count`);
      return json;
    },
  });
  const todayQry = useQuery({
    queryKey: ["todayCnt"],
    enabled: isPm,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/todayCount`);
      return json;
    },
  });
  const thisWeekQry = useQuery({
    queryKey: ["auditsThisWeek"],
    enabled: isPm,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(
        `${apiUrl}/audits/scheduled/thisWeekCnt`,
      );
      return json;
    },
  });
  const completedQry = useQuery({
    queryKey: ["completedCnt"],
    enabled: isPm,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/completed/count`);
      return json;
    },
  });
  const unassignedQry = useQuery({
    queryKey: ["unassignedCnt"],
    enabled: isPm,
    queryFn: async (): Promise<number> => {
      const { json } = await httpClient(`${apiUrl}/audits/scheduled/count`);
      return json;
    },
  });

  if (!isPermissionsPending && permissions === "ROLE_ADMIN") {
    return <Navigate to="/employees" replace />;
  }

  return (
    <>
      <Breadcrumb>
        <BreadcrumbPage>
          <Translate i18nKey="ra.page.dashboard">Home</Translate>
        </BreadcrumbPage>
      </Breadcrumb>

      <h1 className="text-2xl mb-3">Audit dashboard</h1>
      <div className="flex flex-col md:flex-row gap-4 mb-4">
        {!pendingQry.isPending && (
          <PendingAudits pendingCnt={pendingQry.data ?? 0} />
        )}
        {!assignedQry.isPending && (
          <AssignedAudits assignedCnt={assignedQry.data ?? 0} />
        )}
        {!todayQry.isPending && (
          <TodaysAudits todayCnt={todayQry.data ?? 0} />
        )}
        {!thisWeekQry.isPending && (
          <AuditsThisWeek thisWeekCnt={thisWeekQry.data ?? 0} />
        )}
        {!completedQry.isPending && (
          <CompletedAudits completedCnt={completedQry.data ?? 0} />
        )}
        {!unassignedQry.isPending && (
          <UnassignedAudits unassignedCnt={unassignedQry.data ?? 0} />
        )}
      </div>

      <div className="flex gap-4 mb-3">
        <div className="flex-1 min-w-0">
          {!pendingQry.isPending &&
            !assignedQry.isPending &&
            !completedQry.isPending &&
            !unassignedQry.isPending && (
              <AuditStatusChart
                items={{
                  Pending: pendingQry.data ?? 0,
                  Unassigned: unassignedQry.data ?? 0,
                  Assigned: assignedQry.data ?? 0,
                  Completed: completedQry.data ?? 0,
                }}
              />
            )}
        </div>
        <div className="flex-1 min-w-0">
          <UpcomingAudits />
        </div>
      </div>

      <div className="flex gap-4 mb-3">
        <div className="flex-1 min-w-0">
          <AuditsByCity />
        </div>
        <div className="flex-1 min-w-0">
          <AuditsByClient />
        </div>
      </div>

      <div className="flex gap-4 mb-3">
        <div className="flex-1 min-w-0">
          <EmployeeWorkload />
        </div>
        <div className="flex-1 min-w-0">
          <VendorWorkload />
        </div>
      </div>

      <div className="flex gap-4 mb-3">
        <div className="flex-1 min-w-0">
          <NeedsAttention />
        </div>
        <div className="flex-1 min-w-0" />
      </div>
    </>
  );
};

export default Dashboard;
