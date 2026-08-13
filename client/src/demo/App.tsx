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
import { internalEmployees } from "./internalEmployees";
import { pendingAudits } from "./pendingAudits";
import { Dashboard } from "./dashboard/Dashboard";
import { AssignAuditors } from "./pendingAudits/AssignAuditors";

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

      <Resource {...pendingAudits}>
        <Route path=":auditId/assignAuditors" element={<AssignAuditors />} />
      </Resource>
      <Resource {...internalEmployees} />
    </Admin>
  );
}

export default App;
