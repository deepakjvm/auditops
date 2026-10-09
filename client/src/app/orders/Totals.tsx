import { Table, TableBody, TableCell, TableRow } from "@/components/ui/table";
import { Label } from "@/components/ui/label";
import { useRecordContext } from "ra-core";

import { Order } from "../types";

export const Totals = () => {
  const record = useRecordContext<Order>();

  return (
    <>
      <Label className="mt-2">
        Totals
      </Label>
      <Table>
        <TableBody>
          <TableRow>
            <TableCell>
              Sum
            </TableCell>
            <TableCell className="text-right">
              {record?.total_ex_taxes.toLocaleString(undefined, {
                style: "currency",
                currency: "USD",
              })}
            </TableCell>
          </TableRow>
          <TableRow>
            <TableCell>
              Delivery
            </TableCell>
            <TableCell className="text-right">
              {record?.delivery_fees.toLocaleString(undefined, {
                style: "currency",
                currency: "USD",
              })}
            </TableCell>
          </TableRow>
          <TableRow>
            <TableCell>
              Tax (
              {record?.tax_rate.toLocaleString(undefined, {
                style: "percent",
              })}
              )
            </TableCell>
            <TableCell className="text-right">
              {record?.taxes.toLocaleString(undefined, {
                style: "currency",
                currency: "USD",
              })}
            </TableCell>
          </TableRow>
          <TableRow>
            <TableCell className="font-bold">
              Total
            </TableCell>
            <TableCell className="font-bold text-right">
              {record?.total.toLocaleString(undefined, {
                style: "currency",
                currency: "USD",
              })}
            </TableCell>
          </TableRow>
        </TableBody>
      </Table>
    </>
  );
};
