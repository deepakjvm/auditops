import { Resource } from "ra-core";
import { Admin } from "@/components/admin";
import { Route } from "react-router";

import { dataProvider } from "./dataProvider";
import { authProvider } from "./authProvider";
import { i18nProvider } from "./i18nProvider";
import { products } from "./products";
import { categories } from "./categories";
import { orders } from "./orders";
import { customers } from "./customers";
import { reviews } from "./reviews";
import { pendingAudits } from "./pendingAudits";
import { scheduledAudits } from "./scheduledAudits";
import { assigned } from "./assigned";
import { employees } from "./employees";
import { vendors } from "./vendors";
import { Dashboard } from "./dashboard/Dashboard";
import ScheduledShow from "./scheduledAudits/ScheduledShow";
import AssignedShow from "./assigned/AssignedShow";

function App() {
  return (
    <Admin
      dataProvider={dataProvider}
      authProvider={authProvider}
      i18nProvider={i18nProvider}
      dashboard={Dashboard}
    >
      {/* <Resource {...orders} /> */}
      {/* <Resource {...products} /> */}
      {/* <Resource {...categories} /> */}
      {/* <Resource {...customers} /> */}
      {/* <Resource {...reviews} /> */}

      <Resource {...pendingAudits} />
      <Resource {...scheduledAudits}>
        <Route path="forClient/:clientId" element={<ScheduledShow />} />
        <Route path="forClient/:clientId/audit/:auditId" element={<ScheduledShow />} />
      </Resource>
      <Resource {...assigned}>
        <Route path="forClient/:clientId" element={<AssignedShow />} />
        <Route path="forClient/:clientId/audit/:auditId" element={<AssignedShow />} />
      </Resource>
      <Resource {...employees} />
      <Resource {...vendors} />
    </Admin>
  );
}

export default App;
