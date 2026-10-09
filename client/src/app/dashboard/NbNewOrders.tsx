import { ShoppingCart } from "lucide-react";

import CardWithIcon from "./CardWithIcon";

interface Props {
  value?: number;
}

const NbNewOrders = (props: Props) => {
  const { value } = props;
  return (
    <CardWithIcon
      to="/orders"
      icon={ShoppingCart}
      title="New Orders"
      subtitle={value}
    />
  );
};

export default NbNewOrders;
