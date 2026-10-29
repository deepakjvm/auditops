import { createElement, type ReactNode, type FC } from "react";
import { Card } from "@/components/ui/card";
import { Link, type To } from "react-router";
import { cn } from "@/lib/utils";

interface Props {
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  icon: FC<any>;
  to: To;
  onClick?: () => void;
  title?: string;
  subtitle?: ReactNode;
  children?: ReactNode;
  iconBgClass?: string;
  iconColorClass?: string;
  borderAccentClass?: string;
  className?: string;
}

export const CardWithIcon = ({
  icon,
  title,
  subtitle,
  to,
  onClick,
  children,
  iconBgClass = "bg-muted text-muted-foreground",
  iconColorClass = "",
  borderAccentClass,
  className,
}: Props) => (
  <Card
    className={cn(
      "min-h-[52px] flex flex-col flex-1 py-0 gap-0 [&_a]:no-underline [&_a]:text-inherit transition-all hover:shadow-md",
      borderAccentClass,
      className
    )}
  >
    <Link
      to={to || "#"}
      onClick={(e) => {
        if (onClick) {
          e.preventDefault();
          onClick();
        }
      }}
      className={cn("cursor-pointer", children ? "border-b" : "")}
    >
      <div className="relative overflow-hidden py-3 px-4 flex justify-between items-center">
        <div
          className={cn(
            "flex items-center justify-center p-2 rounded-lg transition-colors",
            iconBgClass,
            iconColorClass
          )}
        >
          {createElement(icon, { size: 24 })}
        </div>
        <div className="text-right">
          <p className="text-xs uppercase tracking-wider font-semibold text-muted-foreground">
            {title}
          </p>
          <h2 className="text-xl font-bold tracking-tight">
            {subtitle !== undefined && subtitle !== null && subtitle !== ""
              ? subtitle
              : "0"}
          </h2>
        </div>
      </div>
    </Link>
    {children}
  </Card>
);

export default CardWithIcon;

