import { DollarSign } from "lucide-react";

import { CardWithIcon } from "./CardWithIcon";

interface Props {
  value?: string;
}

const MonthlyRevenue = (props: Props) => {
  const { value } = props;
  return (
    <CardWithIcon
      to="/orders"
      icon={DollarSign}
      title="Monthly Revenue"
      subtitle={value}
    />
  );
};

export default MonthlyRevenue;
