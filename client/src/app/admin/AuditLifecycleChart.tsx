import * as React from "react";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { PieChart as PieChartIcon } from "lucide-react";
import * as echarts from "echarts";
import { AuditKpi } from "./types";
import { formatNumber } from "./utils";

interface AuditLifecycleChartProps {
  audits: AuditKpi;
}

export const AuditLifecycleChart: React.FC<AuditLifecycleChartProps> = ({ audits }) => {
  const chartRef = React.useRef<HTMLDivElement>(null);
  const chartInstance = React.useRef<echarts.ECharts | null>(null);

  React.useEffect(() => {
    if (!chartRef.current) return;

    if (!chartInstance.current) {
      chartInstance.current = echarts.init(chartRef.current);
    }

    const data = [
      { value: audits.completedAudits, name: "Completed", itemStyle: { color: "#10b981" } },
      { value: audits.activeAudits, name: "Active / Assigned", itemStyle: { color: "#6366f1" } },
      { value: audits.scheduledAudits, name: "Scheduled", itemStyle: { color: "#0284c7" } },
      { value: audits.pendingAudits, name: "Pending", itemStyle: { color: "#f59e0b" } },
      { value: audits.cancelledAudits, name: "Cancelled", itemStyle: { color: "#f43f5e" } },
    ].filter((item) => item.value > 0);

    const option: echarts.EChartsOption = {
      tooltip: {
        trigger: "item",
        backgroundColor: "rgba(15, 23, 42, 0.9)",
        borderColor: "transparent",
        textStyle: { color: "#ffffff", fontSize: 12 },
        formatter: (params: any) => {
          return `<div style="font-weight: 600; margin-bottom: 2px;">${params.name}</div>
                  <div>${formatNumber(params.value)} audits (${params.percent}%)</div>`;
        },
      },
      legend: {
        bottom: "0%",
        left: "center",
        icon: "circle",
        itemGap: 14,
        textStyle: {
          fontSize: 11,
          color: "#94a3b8",
        },
      },
      series: [
        {
          name: "Audit Status",
          type: "pie",
          radius: ["50%", "78%"],
          center: ["50%", "44%"],
          avoidLabelOverlap: false,
          itemStyle: {
            borderRadius: 6,
            borderColor: "#ffffff",
            borderWidth: 2,
          },
          label: {
            show: false,
          },
          emphasis: {
            scale: true,
            scaleSize: 8,
            label: {
              show: true,
              fontSize: 14,
              fontWeight: "bold",
              formatter: "{b}\n{d}%",
            },
          },
          data,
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
  }, [audits]);

  return (
    <Card className="border-border/60 shadow-xs h-full flex flex-col justify-between">
      <CardHeader className="pb-2">
        <div className="flex items-center gap-2">
          <div className="p-1.5 rounded-lg bg-emerald-50 text-emerald-600 dark:bg-emerald-950/60 dark:text-emerald-400">
            <PieChartIcon className="size-4" />
          </div>
          <CardTitle className="text-base font-semibold">Audit Lifecycle Distribution</CardTitle>
        </div>
        <CardDescription className="text-xs text-muted-foreground">
          System-wide audit pipeline from pending to completion
        </CardDescription>
      </CardHeader>
      <CardContent className="pt-0">
        <div ref={chartRef} style={{ width: "100%", height: 260 }} />
      </CardContent>
    </Card>
  );
};
