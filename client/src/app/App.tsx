import { Resource, CustomRoutes } from "ra-core";
import { Admin } from "@/components/admin";
import { Route } from "react-router";

import { dataProvider } from "./dataProvider";
import { authProvider } from "./authProvider";
import { SetPasswordPage } from "./auth/SetPasswordPage";
import { ResetPasswordPage } from "./auth/ResetPasswordPage";
import { ForgotPasswordPage } from "./auth/ForgotPasswordPage";

import { pending } from "./pending";
import { scheduled } from "./scheduled";
import { assigned } from "./assigned";
import { completed } from "./completed";
import { proformas } from "./proformas";
import { projectManagers } from "./project-managers";
import { internalAuditors } from "./internal-auditors";
import { vendors } from "./vendors";
import { freelancers } from "./freelancers";
import { cities } from "./cities";
import { clients } from "./clients";
import { Dashboard } from "./dashboard/Dashboard";
import { ProformaShow } from "./proformas/ProformaShow";
import { ProformaAudits } from "./proformas/ProformaAudits";
import { PendingShow } from "./pending/PendingShow";
import { ScheduledShow } from "./scheduled/ScheduledShow";
import { ScheduledList } from "./scheduled/ScheduledList";
import { AssignedShow } from "./assigned/AssignedShow";
import { InReviewShow, inReview } from "./in-review";
import { CompletedShow } from "./completed/CompletedShow";
import {
  auditorDue,
  AuditorDueShow,
  auditorUpcoming,
  AuditorUpcomingShow,
  auditorInReview,
  AuditorInReviewShow,
  auditorBilling,
  AuditorBillingShow,
  BillingRequestPage,
  auditorCompleted,
  AuditorCompletedShow,
  AuditorSelfiePage,
  AuditorQcMediaPage,
} from "./auditor";
import {
  pmBilling,
  AuditorBillingShow as PmAuditorBillingShow,
  PmBillingReviewPage,
} from "./pm-billing";
import { completedBilling, CompletedBillingShow } from "./completed-billing";
import { cancelledAudits, CancelledShow } from "./cancelled";

function App() {
  return (
    <Admin
      dataProvider={dataProvider}
      authProvider={authProvider}
      dashboard={Dashboard}
    >
      <CustomRoutes noLayout>
        <Route path="/set-password" element={<SetPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      </CustomRoutes>
      <CustomRoutes>
        <Route path="/audits/:id/selfies" element={<AuditorSelfiePage />} />
        <Route path="/audits/:id/qc-media" element={<AuditorQcMediaPage />} />
      </CustomRoutes>
      {(permissions) => {
        if (permissions === "ROLE_BUSINESS_HEAD") {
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
              <Resource {...inReview}>
                <Route path="forClient/:clientId" element={<InReviewShow />} />
              </Resource>
              <Resource {...completed}>
                <Route path="forClient/:clientId" element={<CompletedShow />} />
              </Resource>
              <Resource {...cancelledAudits}>
                <Route path="forClient/:clientId" element={<CancelledShow />} />
              </Resource>
              <Resource {...pmBilling}>
                <Route
                  path="forClient/:clientId"
                  element={<PmAuditorBillingShow />}
                />
                <Route path=":id" element={<PmBillingReviewPage />} />
              </Resource>
              <Resource {...completedBilling}>
                <Route
                  path="forClient/:clientId"
                  element={<CompletedBillingShow />}
                />
                <Route path=":id" element={<PmBillingReviewPage />} />
              </Resource>
              <Resource {...projectManagers} />
              <Resource {...internalAuditors} />
              <Resource {...vendors} />
              <Resource {...freelancers} />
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
                <Route path=":id/selfies" element={<AuditorSelfiePage />} />
                <Route path=":id/qc-media" element={<AuditorQcMediaPage />} />
              </Resource>
              <Resource {...auditorInReview}>
                <Route
                  path="forClient/:clientId"
                  element={<AuditorInReviewShow />}
                />
              </Resource>
              <Resource {...auditorBilling}>
                <Route
                  path="forClient/:clientId"
                  element={<AuditorBillingShow />}
                />
                <Route path=":id" element={<BillingRequestPage />} />
                <Route path=":id/request" element={<BillingRequestPage />} />
              </Resource>
              <Resource {...auditorCompleted}>
                <Route
                  path="forClient/:clientId"
                  element={<AuditorCompletedShow />}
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
            <Resource {...inReview}>
              <Route path="forClient/:clientId" element={<InReviewShow />} />
            </Resource>
            <Resource {...completed}>
              <Route path="forClient/:clientId" element={<CompletedShow />} />
            </Resource>
            <Resource {...cancelledAudits}>
              <Route path="forClient/:clientId" element={<CancelledShow />} />
            </Resource>
            <Resource {...pmBilling}>
              <Route
                path="forClient/:clientId"
                element={<PmAuditorBillingShow />}
              />
              <Route path=":id" element={<PmBillingReviewPage />} />
            </Resource>
            <Resource {...completedBilling}>
              <Route
                path="forClient/:clientId"
                element={<CompletedBillingShow />}
              />
              <Route path=":id" element={<PmBillingReviewPage />} />
            </Resource>
            <Resource {...vendors} />
            <Resource {...freelancers} />
            <Resource {...cities} />
            <Resource {...clients} />
            <Resource name="internal-auditors" recordRepresentation="name" />
            <Resource name="project-managers" recordRepresentation="name" />
            <Resource name="brands" recordRepresentation="name" />
            <Resource name="variables" recordRepresentation="name" />
          </>
        );
      }}
    </Admin>
  );
}

export default App;
