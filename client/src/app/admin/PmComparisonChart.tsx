import * as React from "react";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { BarChart3 } from "lucide-react";
import * as echarts from "echarts";
import { PmWorkload } from "./types";

interface PmComparisonChartProps {
  projectManagers: PmWorkload[];
}

export const PmComparisonChart: React.FC<PmComparisonChartProps> = ({ projectManagers }) => {
  const chartRef = React.useRef<HTMLDivElement>(null);
  const chartInstance = React.useRef<echarts.ECharts | null>(null);

  React.useEffect(() => {
    if (!chartRef.current || projectManagers.length === 0) return;

    if (!chartInstance.current) {
      chartInstance.current = echarts.init(chartRef.current);
    }

    // Top 8 PMs by total audits
    const sorted = [...projectManagers]
      .sort((a, b) => b.totalAudits - a.totalAudits)
      .slice(0, 8);

    const names = sorted.map((p) => p.name);
    const completed = sorted.map((p) => p.completedAudits);
    const active = sorted.map((p) => p.activeAudits);
    const scheduled = sorted.map((p) => p.scheduledAudits);
    const pending = sorted.map((p) => p.pendingAudits);

    const option: echarts.EChartsOption = {
      tooltip: {
        trigger: "axis",
        axisPointer: { type: "shadow" },
        backgroundColor: "rgba(15, 23, 42, 0.9)",
        borderColor: "transparent",
        textStyle: { color: "#ffffff", fontSize: 12 },
      },
      legend: {
        bottom: "0%",
        icon: "roundRect",
        itemGap: 14,
        textStyle: { fontSize: 11, color: "#94a3b8" },
        data: ["Completed", "Active", "Scheduled", "Pending"],
      },
      grid: {
        left: "3%",
        right: "4%",
        top: "8%",
        bottom: "14%",
        containLabel: true,
      },
      xAxis: {
        type: "category",
        data: names,
        axisLine: { lineStyle: { color: "#cbd5e1" } },
        axisLabel: {
          interval: 0,
          rotate: names.some((n) => n.length > 10) ? 20 : 0,
          fontSize: 11,
          color: "#64748b",
        },
      },
      yAxis: {
        type: "value",
        splitLine: { lineStyle: { type: "dashed", opacity: 0.3 } },
      },
      series: [
        {
          name: "Completed",
          type: "bar",
          stack: "total",
          color: "#10b981",
          data: completed,
          emphasis: { focus: "series" },
        },
        {
          name: "Active",
          type: "bar",
          stack: "total",
          color: "#6366f1",
          data: active,
          emphasis: { focus: "series" },
        },
        {
          name: "Scheduled",
          type: "bar",
          stack: "total",
          color: "#0284c7",
          data: scheduled,
          emphasis: { focus: "series" },
        },
        {
          name: "Pending",
          type: "bar",
          stack: "total",
          color: "#f59e0b",
          data: pending,
          emphasis: { focus: "series" },
        },
      ],
    };

    chartInstance.current.setOption(option);

    const handleResize = () => {
      chartInstance.current?.resize();
    };

    window.addEventListener("resize", handleResize);

    return () => {
      window.removeEventListener("resize", handleResize);
      chartInstance.current?.dispose();
      chartInstance.current = null;
    };
  }, [projectManagers]);

  return (
    <Card className="border-border/60 shadow-xs h-full flex flex-col justify-between">
      <CardHeader className="pb-2">
        <div className="flex items-center gap-2">
          <div className="p-1.5 rounded-lg bg-indigo-50 text-indigo-600 dark:bg-indigo-950/60 dark:text-indigo-400">
            <BarChart3 className="size-4" />
          </div>
          <CardTitle className="text-base font-semibold">PM Workload & Delivery Comparison</CardTitle>
        </div>
        <CardDescription className="text-xs text-muted-foreground">
          Audit allocation and completion velocity across project managers
        </CardDescription>
      </CardHeader>
      <CardContent className="pt-0">
        <div ref={chartRef} style={{ width: "100%", height: 260 }} />
      </CardContent>
    </Card>
  );
};
