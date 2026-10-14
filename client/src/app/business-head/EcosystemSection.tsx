import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Building2, MapPin, ArrowRight } from "lucide-react";
import { BusinessHeadClientMetric, CityDistribution } from "./types";
import { formatCurrency, formatNumber } from "./utils";
import { Link } from "react-router";

interface EcosystemSectionProps {
  topClients: BusinessHeadClientMetric[];
  cityDistribution: CityDistribution[];
}

export const EcosystemSection: React.FC<EcosystemSectionProps> = ({
  topClients,
  cityDistribution,
}) => {
  return (
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
      {/* Top Clients */}
      <Card className="border-border/60 shadow-xs">
        <CardHeader className="pb-3 flex flex-row items-center justify-between">
          <div>
            <div className="flex items-center gap-2">
              <div className="p-1.5 rounded-lg bg-blue-50 text-blue-600 dark:bg-blue-950/60 dark:text-blue-400">
                <Building2 className="size-4" />
              </div>
              <CardTitle className="text-base font-semibold">Top Clients by Audit Volume</CardTitle>
            </div>
            <CardDescription className="text-xs text-muted-foreground mt-0.5">
              Client accounts with the highest audit demand and proforma value
            </CardDescription>
          </div>
          <Button variant="ghost" size="sm" asChild className="h-8 text-xs gap-1">
            <Link to="/clients">
              All Clients
              <ArrowRight className="size-3" />
            </Link>
          </Button>
        </CardHeader>
        <CardContent>
          <div className="space-y-3">
            {topClients.slice(0, 5).map((client) => {
              const completionRate =
                client.totalAudits > 0
                  ? Math.round((client.completedAudits / client.totalAudits) * 100)
                  : 0;

              return (
                <div
                  key={client.id}
                  className="rounded-lg border border-border/50 p-3 hover:bg-muted/30 transition-colors"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="font-semibold text-xs text-foreground flex items-center gap-2">
                        {client.name}
                        {client.proformaAmount > 0 && (
                          <Badge variant="outline" className="text-[10px] font-normal py-0">
                            {formatCurrency(client.proformaAmount)}
                          </Badge>
                        )}
                      </div>
                      <div className="text-[11px] text-muted-foreground mt-0.5">
                        {formatNumber(client.totalAudits)} Audits • {formatNumber(client.activeAudits)} Active
                      </div>
                    </div>
                    <div className="text-right">
                      <span className="text-xs font-bold text-foreground">
                        {completionRate}%
                      </span>
                      <span className="block text-[10px] text-muted-foreground">completed</span>
                    </div>
                  </div>

                  <div className="mt-2 h-1.5 w-full rounded-full bg-muted overflow-hidden">
                    <div
                      className="h-full bg-blue-500 rounded-full transition-all duration-300"
                      style={{ width: `${Math.min(completionRate, 100)}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        </CardContent>
      </Card>

      {/* City Coverage */}
      <Card className="border-border/60 shadow-xs">
        <CardHeader className="pb-3 flex flex-row items-center justify-between">
          <div>
            <div className="flex items-center gap-2">
              <div className="p-1.5 rounded-lg bg-emerald-50 text-emerald-600 dark:bg-emerald-950/60 dark:text-emerald-400">
                <MapPin className="size-4" />
              </div>
              <CardTitle className="text-base font-semibold">Geographic City Footprint</CardTitle>
            </div>
            <CardDescription className="text-xs text-muted-foreground mt-0.5">
              Hubs and regional operational density
            </CardDescription>
          </div>
          <Button variant="ghost" size="sm" asChild className="h-8 text-xs gap-1">
            <Link to="/cities">
              All Cities
              <ArrowRight className="size-3" />
            </Link>
          </Button>
        </CardHeader>
        <CardContent>
          <div className="space-y-3">
            {cityDistribution.slice(0, 5).map((city) => {
              const completionRate =
                city.totalAudits > 0
                  ? Math.round((city.completedAudits / city.totalAudits) * 100)
                  : 0;

              return (
                <div
                  key={city.id}
                  className="rounded-lg border border-border/50 p-3 hover:bg-muted/30 transition-colors"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="font-semibold text-xs text-foreground flex items-center gap-1.5">
                        <MapPin className="size-3 text-emerald-500" />
                        {city.name}
                      </div>
                      <div className="text-[11px] text-muted-foreground mt-0.5">
                        {formatNumber(city.totalAudits)} Audits logged
                      </div>
                    </div>
                    <div className="text-right">
                      <span className="text-xs font-bold text-emerald-600 dark:text-emerald-400">
                        {formatNumber(city.completedAudits)} Done
                      </span>
                      <span className="block text-[10px] text-muted-foreground">
                        {completionRate}% rate
                      </span>
                    </div>
                  </div>

                  <div className="mt-2 h-1.5 w-full rounded-full bg-muted overflow-hidden">
                    <div
                      className="h-full bg-emerald-500 rounded-full transition-all duration-300"
                      style={{ width: `${Math.min(completionRate, 100)}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        </CardContent>
      </Card>
    </div>
  );
};
