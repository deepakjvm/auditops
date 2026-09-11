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

import { pending } from "./pending";
import { scheduled } from "./scheduled";
import { assigned } from "./assigned";
import { completed } from "./completed";
import { proformas } from "./proformas";
import { employees } from "./employees";
import { vendors } from "./vendors";
import { Dashboard } from "./dashboard/Dashboard";
import { ProformaShow } from "./proformas/ProformaShow";
import { ProformaAudits } from "./proformas/ProformaAudits";
import { PendingShow } from "./pending/PendingShow";
import { ScheduledShow } from "./scheduled/ScheduledShow";
import { AssignedShow } from "./assigned/AssignedShow";
import { CompletedShow } from "./completed/CompletedShow";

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

      <Resource {...proformas}>
        <Route path="forClient/:clientId" element={<ProformaShow />} />
        <Route path=":proformaId/audits" element={<ProformaAudits />} />
      </Resource>
      <Resource {...pending}>
        <Route path="forClient/:clientId" element={<PendingShow />} />
      </Resource>
      <Resource {...scheduled}>
        <Route path="forClient/:clientId" element={<ScheduledShow />} />
        <Route path="forClient/:clientId/assignAuditors" element={<ScheduledShow />} />
      </Resource>
      <Resource {...assigned}>
        <Route path="forClient/:clientId" element={<AssignedShow />} />
      </Resource>
      <Resource {...completed}>
        <Route path="forClient/:clientId" element={<CompletedShow />} />
      </Resource>

      <Resource {...employees} />
      <Resource {...vendors} />
    </Admin>
  );
}

export default App;
