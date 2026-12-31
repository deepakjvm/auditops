import { Resource, CustomRoutes } from "ra-core";
import { Admin } from "@/components/admin";
import { Navigate, Route } from "react-router";

import { dataProvider } from "./dataProvider";
import { authProvider } from "./authProvider";
import { SetPasswordPage } from "./auth/SetPasswordPage";
import { ResetPasswordPage } from "./auth/ResetPasswordPage";
import { ForgotPasswordPage } from "./auth/ForgotPasswordPage";
import { ExternalAuditPage } from "./external/ExternalAuditPage";

import { proformas } from "./proformas";
import { audits } from "./audits2";
import { oyoAudits } from "./oyo-audits";
import { projectManagers } from "./project-managers";
import { internalAuditors } from "./internal-auditors";
import { vendors } from "./vendors";
import { freelancers } from "./freelancers";
import { cities } from "./cities";
import { clients } from "./clients";
import { Dashboard } from "./dashboard/Dashboard";
import { ImportAuditsPage } from "./audits/ImportAuditsPage";
import { BulkUpdatePage } from "./audits/BulkUpdatePage";
import { ChangesAfterSchedule } from "./audits/ChangesAfterSchedule";
import { RescheduledAuditsPage } from "./audits/RescheduledAuditsPage";
import { ClientBillingPage } from "./audits/ClientBillingPage";
import { InternalAuditorsSchedulePage } from "./internal-auditors/InternalAuditorsSchedulePage";
import { AuditorAssignmentRemoved } from "./auditor/AuditorAssignmentRemoved";
import {
  AuditorDashboard,
  auditorRunning,
  auditorUpcoming,
  AuditorUpcomingShow,
  auditorInReview,
  AuditorInReviewShow,
  auditorBilling,
  auditorInReviewBilling,
  auditorCompletedBilling,
  AuditorBillingShow,
  BillingRequestPage,
  auditorCompleted,
  AuditorCompletedShow,
  AuditorSelfiePage,
  AuditorQcMediaPage,
} from "./auditor";
import {
  billing,
  BillingShow,
  PmBillingReviewPage,
} from "./billing";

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
        <Route path="/external/audit/:token" element={<ExternalAuditPage />} />
        <Route path="/external/audit/:token/selfies" element={<AuditorSelfiePage />} />
        <Route path="/external/audit/:token/qc-media" element={<AuditorQcMediaPage />} />
      </CustomRoutes>
      <CustomRoutes>
        <Route path="/audits/import" element={<ImportAuditsPage />} />
        <Route path="/audits/update" element={<BulkUpdatePage />} />
        <Route path="/audits/changes-after-schedule" element={<ChangesAfterSchedule />} />
        <Route path="/auditors-schedule" element={<InternalAuditorsSchedulePage />} />
        <Route path="/audits/rescheduled" element={<RescheduledAuditsPage />} />
        <Route path="/client-billing" element={<ClientBillingPage />} />
        <Route path="/auditor/dashboard" element={<AuditorDashboard />} />
        <Route path="/auditor/assignment-removed" element={<AuditorAssignmentRemoved />} />
        <Route path="/audits/:id/selfies" element={<AuditorSelfiePage />} />
        <Route path="/audits/:id/qc-media" element={<AuditorQcMediaPage />} />

        {/* Backward compatibility redirects for billing */}
        <Route path="/audits/billing/:id" element={<PmBillingReviewPage />} />
        <Route path="/audits/billing/forClient/:clientId" element={<BillingShow />} />
        <Route path="/audits/completed-billing" element={<Navigate to="/billing?tab=approved" replace />} />
        <Route path="/audits/completed-billing/:id" element={<PmBillingReviewPage />} />
      </CustomRoutes>
      {(permissions) => {
        if (permissions === "ROLE_BUSINESS_HEAD") {
          return (
            <>
              <Resource {...proformas} />
              <Resource {...audits} options={{ label: "Retail Audits" }}>
                <Route path="rescheduled" element={<RescheduledAuditsPage />} />
                <Route path="changes-after-schedule" element={<ChangesAfterSchedule />} />
              </Resource>
              <Resource {...oyoAudits} />
              <Resource {...billing}>
                <Route
                  path="forClient/:clientId"
                  element={<BillingShow />}
                />
                <Route path=":id" element={<PmBillingReviewPage />} />
              </Resource>
              <Resource {...projectManagers} />
              <Resource {...internalAuditors} />
              <Resource {...vendors} />
              <Resource {...freelancers} />
              <Resource {...cities} />
              <Resource {...clients} />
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
              <Resource {...auditorRunning}>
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
                <Route path="requests/:billingId" element={<BillingRequestPage />} />
                <Route path=":id" element={<BillingRequestPage />} />
                <Route path=":id/request" element={<BillingRequestPage />} />
              </Resource>
              <Resource {...auditorInReviewBilling}>
                <Route path="requests/:billingId" element={<BillingRequestPage />} />
                <Route path=":id" element={<BillingRequestPage />} />
                <Route path=":id/request" element={<BillingRequestPage />} />
              </Resource>
              <Resource {...auditorCompletedBilling}>
                <Route path="requests/:billingId" element={<BillingRequestPage />} />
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
            <Resource {...proformas} />
            <Resource {...audits}>
              <Route path="import" element={<ImportAuditsPage />} />
              <Route path="update" element={<BulkUpdatePage />} />
            </Resource>
            <Resource {...billing}>
              <Route
                path="forClient/:clientId"
                element={<BillingShow />}
              />
              <Route path=":id" element={<PmBillingReviewPage />} />
            </Resource>
            <Resource {...vendors} />
            <Resource {...freelancers} />
            <Resource {...cities} />
            <Resource {...clients} />
            <Resource {...internalAuditors} />
            <Resource {...projectManagers} />
            <Resource name="brands" recordRepresentation="name" />
            <Resource name="variables" recordRepresentation="name" />
          </>
        );
      }}
    </Admin>
  );
}

export default App;
