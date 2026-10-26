import * as React from "react";
import { Card, CardContent } from "@/components/ui/card";
import { BarChart3 } from "lucide-react";
import * as echarts from "echarts";

const statusColorGradients: Record<string, [string, string]> = {
  "Next 7 days": ["#99f6e4", "#0d9488"],
  "Next 7 Days": ["#99f6e4", "#0d9488"],
  Unscheduled: ["#fde68a", "#f59e0b"],
  Pending: ["#fde68a", "#f59e0b"],
  Unassigned: ["#7dd3fc", "#0284c7"],
  Scheduled: ["#7dd3fc", "#0284c7"],
  Assigned: ["#a5b4fc", "#6366f1"],
  Completed: ["#6ee7b7", "#059669"],
};

const AuditStatusChart = ({ items }: { items: Record<string, number> }) => {
  const chartRef = React.useRef<HTMLDivElement>(null);
  const chartInstance = React.useRef<echarts.ECharts | null>(null);

  React.useEffect(() => {
    if (!items) return;
    if (chartRef.current) {
      if (!chartInstance.current) {
        chartInstance.current = echarts.init(chartRef.current);
      }

      const categories = Object.keys(items);
      const data = categories.map((cat) => {
        const [startColor, endColor] = statusColorGradients[cat] || [
          "#94a3b8",
          "#64748b",
        ];
        return {
          value: items[cat] ?? 0,
          itemStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
              { offset: 0, color: startColor },
              { offset: 1, color: endColor },
            ]),
            borderRadius: [0, 6, 6, 0],
          },
        };
      });

      const option = {
        tooltip: {
          trigger: "axis",
          axisPointer: { type: "shadow" },
          backgroundColor: "rgba(15, 23, 42, 0.85)",
          borderColor: "transparent",
          textStyle: { color: "#ffffff" },
          padding: [8, 12],
        },
        grid: {
          left: "8%",
          right: "10%",
          top: "8%",
          bottom: "10%",
          containLabel: true,
        },
        xAxis: {
          type: "value",
          splitLine: {
            lineStyle: {
              type: "dashed",
              opacity: 0.25,
            },
          },
        },
        yAxis: {
          type: "category",
          inverse: true,
          data: categories,
          axisLine: { show: false },
          axisTick: { show: false },
          axisLabel: {
            fontWeight: 500,
          },
        },
        series: [
          {
            name: "Audit Count",
            type: "bar",
            barWidth: "45%",
            data,
          },
        ],
      };

      chartInstance.current.setOption(option);
    }

    const handleResize = () => {
      chartInstance.current?.resize();
    };

    window.addEventListener("resize", handleResize);

    return () => {
      window.removeEventListener("resize", handleResize);
      chartInstance.current?.dispose();
      chartInstance.current = null;
    };
  }, [items]);

  return (
    <Card>
      <CardContent className="flex flex-col gap-4">
        <div className="flex items-center gap-2">
          <div className="p-1.5 rounded-lg bg-indigo-50 text-indigo-600 dark:bg-indigo-950/60 dark:text-indigo-400">
            <BarChart3 className="size-5" />
          </div>
          <h2 className="text-xl font-semibold">Audit Status</h2>
        </div>
        <div>
          <div ref={chartRef} style={{ width: "100%", height: 300 }} />
        </div>
      </CardContent>
    </Card>
  );
};

export default AuditStatusChart;

