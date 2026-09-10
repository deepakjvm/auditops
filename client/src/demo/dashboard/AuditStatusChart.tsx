import * as React from "react";
import { Card, CardContent } from "@/components/ui/card";
import * as echarts from "echarts";

const AuditStatusChart = ({ items }) => {
  const chartRef = React.useRef<HTMLDivElement>(null);
  const chartInstance = React.useRef<echarts.ECharts | null>(null);

  React.useEffect(() => {
    if (!items) return;
    if (chartRef.current) {
      if (!chartInstance.current) {
        chartInstance.current = echarts.init(chartRef.current);
      }

      const option = {
        grid: {
          left: "15%"
        },
        xAxis: {
          type: "value"
        },
        yAxis: {
          data: Object.keys(items)
        },
        series: [
          {
            name: "Audit status",
            type: "bar",
            data: Object.values(items)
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
        <h2 className="text-xl">Audit Status</h2>
        <div>
          <div ref={chartRef} style={{ width: "100%", height: 300 }} />
        </div>
      </CardContent>
    </Card>
  );
};

export default AuditStatusChart;
