import { useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import { useGetList, Translate } from "ra-core";
import { subDays, startOfDay } from "date-fns";
import { Breadcrumb, BreadcrumbPage } from "@/components/admin";

import MonthlyRevenue from "./MonthlyRevenue";
import NbNewOrders from "./NbNewOrders";
import PendingOrders from "./PendingOrders";
import PendingReviews from "./PendingReviews";
import NewCustomers from "./NewCustomers";
import OrderChart from "./OrderChart";

import { apiUrl } from "../dataProvider";

import PendingAudits from "./PendingAudits";
import AssignedAudits from "./AssignedAudits";
import TodaysAudits from "./TodaysAudits";
import AuditsThisWeek from "./AuditsThisWeek";
import CompletedAudits from "./CompletedAudits";
import UnassignedAudits from "./UnassignedAudits";
import AuditStatusChart from "./AuditStatusChart";
import UpcomingAudits from "./UpcomingAudits";
import AuditsByCity from "./AuditsByCity";
import EmployeeWorkload from "./EmployeeWorkload";
import VendorWorkload from "./VendorWorkload";
import NeedsAttention from "./NeedsAttention";

import { Order } from "../types";

interface OrderStats {
  revenue: number;
  nbNewOrders: number;
  pendingOrders: Order[];
}

interface State {
  nbNewOrders?: number;
  pendingOrders?: Order[];
  recentOrders?: Order[];
  revenue?: string;
}

export const Dashboard = () => {
  const pendingQry = useQuery({
    queryKey: ["pendingCnt"],
    queryFn: async (): Promise<number> => {
      const response = await fetch(
        `${apiUrl}/audits/pending/count`,
      );
      return await response.json();
    },
  });
  const assignedQry = useQuery({
    queryKey: ["assignedCnt"],
    queryFn: async () => {
      const response = await fetch(
        `${apiUrl}/audits/assigned/count`,
      );
      return await response.json();
    },
  });
  const todayQry = useQuery({
    queryKey: ["todayCnt"],
    queryFn: async () => {
      const response = await fetch(
        `${apiUrl}/audits/todayCount`,
      );
      return await response.json();
    },
  });
  const thisWeekQry = useQuery({
    queryKey: ["auditsThisWeek"],
    queryFn: async () => {
      const response = await fetch(
        `${apiUrl}/audits/scheduled/thisWeekCnt`,
      );
      return response.json();
    },
  });
  const completedQry = useQuery({
    queryKey: ["completedCnt"],
    queryFn: async () => {
      const response = await fetch(
        `${apiUrl}/audits/completed/count`,
      );
      return await response.json();
    },
  });
  const unassignedQry = useQuery({
    queryKey: ["unassignedCnt"],
    queryFn: async () => {
      const response = await fetch(
        `${apiUrl}/audits/scheduled/count`,
      );
      return await response.json();
    },
  });

  // const aMonthAgo = useMemo(() => subDays(startOfDay(new Date()), 30), []);

  // const { data: orders } = useGetList<Order>("orders", {
  //   filter: { date_gte: aMonthAgo.toISOString() },
  //   sort: { field: "date", order: "DESC" },
  //   pagination: { page: 1, perPage: 50 },
  // });

  // const aggregation = useMemo<State>(() => {
  //   if (!orders) return {};
  //   const aggregations = orders
  //     .filter((order) => order.status !== "cancelled")
  //     .reduce(
  //       (stats: OrderStats, order) => {
  //         if (order.status !== "cancelled") {
  //           stats.revenue += order.total;
  //           stats.nbNewOrders++;
  //         }
  //         if (order.status === "ordered") {
  //           stats.pendingOrders.push(order);
  //         }
  //         return stats;
  //       },
  //       {
  //         revenue: 0,
  //         nbNewOrders: 0,
  //         pendingOrders: [],
  //       },
  //     );
  //   return {
  //     recentOrders: orders,
  //     revenue: aggregations.revenue.toLocaleString(undefined, {
  //       style: "currency",
  //       currency: "USD",
  //       minimumFractionDigits: 0,
  //       maximumFractionDigits: 0,
  //     }),
  //     nbNewOrders: aggregations.nbNewOrders,
  //     pendingOrders: aggregations.pendingOrders,
  //   };
  // }, [orders]);

  // const { nbNewOrders, pendingOrders, revenue, recentOrders } = aggregation;
  // return (
  //   <>
  //     <Breadcrumb>
  //       <BreadcrumbPage>
  //         <Translate i18nKey="ra.page.dashboard">Home</Translate>
  //       </BreadcrumbPage>
  //     </Breadcrumb>
  //     <div className="flex flex-col md:flex-row gap-4 mb-4">
  //       <div className="flex flex-col gap-4 md:basis-1/2">
  //         <div className="flex flex-col md:flex-row gap-4">
  //           <MonthlyRevenue value={revenue} />
  //           <NbNewOrders value={nbNewOrders} />
  //         </div>
  //         <div>
  //           <OrderChart orders={recentOrders} />
  //         </div>
  //         <div>
  //           <PendingOrders orders={pendingOrders} />
  //         </div>
  //       </div>
  //       <div className="md:basis-1/2">
  //         <div className="flex flex-col md:flex-row gap-4">
  //           <PendingReviews />
  //           <NewCustomers />
  //         </div>
  //       </div>
  //     </div>
  //   </>
  // );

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
          <PendingAudits pendingCnt={pendingQry.data} />
        )}
        {!assignedQry.isPending && (
          <AssignedAudits assignedCnt={assignedQry.data} />
        )}
        {!todayQry.isPending && <TodaysAudits todayCnt={todayQry.data} />}
        {!thisWeekQry.isPending && (
          <AuditsThisWeek thisWeekCnt={thisWeekQry.data} />
        )}
        {!completedQry.isPending && (
          <CompletedAudits completedCnt={completedQry.data} />
        )}
        {!unassignedQry.isPending && (
          <UnassignedAudits unassignedCnt={unassignedQry.data} />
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
                  Pending: pendingQry.data,
                  Unassigned: unassignedQry.data,
                  Assigned: assignedQry.data,
                  Completed: completedQry.data,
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
          <EmployeeWorkload />
        </div>
      </div>

      <div className="flex gap-4 mb-3">
        <div className="flex-1 min-w-0">
          <VendorWorkload />
        </div>
        <div className="flex-1 min-w-0">
          <NeedsAttention />
        </div>
      </div>
    </>
  );
};

export default Dashboard;
