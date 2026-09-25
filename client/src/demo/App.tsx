import { Resource } from "ra-core";
import { Admin } from "@/components/admin";
import { Route } from "react-router";

import { dataProvider } from "./dataProvider";
import { authProvider } from "./authProvider";
import { i18nProvider } from "./i18nProvider";

import { pending } from "./pending";
import { scheduled } from "./scheduled";
import { assigned } from "./assigned";
import { completed } from "./completed";
import { proformas } from "./proformas";
import { employees } from "./employees";
import { vendors } from "./vendors";
import { cities } from "./cities";
import { clients } from "./clients";
import { Dashboard } from "./dashboard/Dashboard";
import { ProformaShow } from "./proformas/ProformaShow";
import { ProformaAudits } from "./proformas/ProformaAudits";
import { PendingShow } from "./pending/PendingShow";
import { ScheduledShow } from "./scheduled/ScheduledShow";
import { ScheduledList } from "./scheduled/ScheduledList";
import { AssignedShow } from "./assigned/AssignedShow";
import { CompletedShow } from "./completed/CompletedShow";
import {
  auditorDue,
  AuditorDueShow,
  auditorUpcoming,
  AuditorUpcomingShow,
  auditorBilling,
  AuditorBillingShow,
  BillingRequestPage,
} from "./auditor";

function App() {
  return (
    <Admin
      dataProvider={dataProvider}
      authProvider={authProvider}
      i18nProvider={i18nProvider}
      dashboard={Dashboard}
    >
      {(permissions) => {
        if (permissions === "ROLE_ADMIN") {
          return (
            <>
              <Resource {...employees} />
              <Resource {...vendors} />
              <Resource {...cities} />
              <Resource {...clients} />
              <Resource name="brands" recordRepresentation="name" />
              <Resource name="variables" recordRepresentation="name" />
            </>
          );
        }

        if (permissions === "ROLE_AUDITOR") {
          return (
            <>
              <Resource {...auditorUpcoming}>
                <Route
                  path="forClient/:clientId"
                  element={<AuditorUpcomingShow />}
                />
              </Resource>
              <Resource {...auditorDue}>
                <Route
                  path="forClient/:clientId"
                  element={<AuditorDueShow />}
                />
              </Resource>
              <Resource {...auditorBilling}>
                <Route
                  path="forClient/:clientId"
                  element={<AuditorBillingShow />}
                />
                <Route
                  path=":id"
                  element={<BillingRequestPage />}
                />
                <Route
                  path=":id/request"
                  element={<BillingRequestPage />}
                />
              </Resource>
              <Resource name="cities" recordRepresentation="name" />
              <Resource name="clients" recordRepresentation="name" />
              <Resource name="brands" recordRepresentation="name" />
            </>
          );
        }

        return (
          <>
            <Resource {...proformas}>
              <Route path="forClient/:clientId" element={<ProformaShow />} />
              <Route path=":proformaId/audits" element={<ProformaAudits />} />
            </Resource>
            <Resource {...pending}>
              <Route path="forClient/:clientId" element={<PendingShow />} />
            </Resource>
            <Resource {...scheduled}>
              <Route path="assignAuditors" element={<ScheduledList />} />
              <Route path="forClient/:clientId" element={<ScheduledShow />} />
              <Route
                path="forClient/:clientId/assignAuditors"
                element={<ScheduledShow />}
              />
            </Resource>
            <Resource {...assigned}>
              <Route path="forClient/:clientId" element={<AssignedShow />} />
            </Resource>
            <Resource {...completed}>
              <Route path="forClient/:clientId" element={<CompletedShow />} />
            </Resource>
            <Resource name="employees" recordRepresentation="name" />
            <Resource name="vendors" recordRepresentation="name" />
            <Resource name="variables" recordRepresentation="name" />
            <Resource name="cities" recordRepresentation="name" />
            <Resource name="clients" recordRepresentation="name" />
            <Resource name="brands" recordRepresentation="name" />
          </>
        );
      }}
    </Admin>
  );
}

export default App;
