import { Resource, CustomRoutes } from "ra-core";
import { Admin } from "@/components/admin";
import { Navigate, Route, useParams } from "react-router";

import { dataProvider } from "./dataProvider";
import { authProvider } from "./authProvider";
import { SetPasswordPage } from "./auth/SetPasswordPage";
import { ResetPasswordPage } from "./auth/ResetPasswordPage";
import { ForgotPasswordPage } from "./auth/ForgotPasswordPage";
import { ExternalAuditPage } from "./external/ExternalAuditPage";

import { proformas } from "./proformas2";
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
import { UpdateAuditsPage } from "./audits/UpdateAuditsPage";
import { ChangesAfterCompletionPage } from "./audits/ChangesAfterCompletionPage";
import { RescheduledAuditsPage } from "./audits/RescheduledAuditsPage";
import { InternalAuditorsSchedulePage } from "./internal-auditors/InternalAuditorsSchedulePage";
import { AuditorAssignmentRemovedPage } from "./auditor/AuditorAssignmentRemovedPage";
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
  billing,
  BillingShow,
  PmBillingReviewPage,
} from "./billing";

const ProformaAuditsRedirect = () => {
  const { proformaId } = useParams();
  return <Navigate to={`/audits?proformaId=${proformaId}`} replace />;
};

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
        <Route path="/audits/update" element={<UpdateAuditsPage />} />
        <Route path="/audits/changes-after-completion" element={<ChangesAfterCompletionPage />} />
        <Route path="/internal-auditors-schedule" element={<InternalAuditorsSchedulePage />} />
        <Route path="/audits/rescheduled" element={<RescheduledAuditsPage />} />
        <Route path="/audits/rescheduling" element={<RescheduledAuditsPage />} />
        <Route path="/auditor/assignment-removed" element={<AuditorAssignmentRemovedPage />} />
        <Route path="/audits/:id/selfies" element={<AuditorSelfiePage />} />
        <Route path="/audits/:id/qc-media" element={<AuditorQcMediaPage />} />

        {/* Backward compatibility redirects for proformas2 and audits2 */}
        <Route path="/proformas2" element={<Navigate to="/proformas" replace />} />
        <Route path="/proformas2/create" element={<Navigate to="/audits/import" replace />} />
        <Route path="/proformas/create" element={<Navigate to="/audits/import" replace />} />
        <Route path="/proformas2/:proformaId/audits" element={<ProformaAuditsRedirect />} />
        <Route path="/audits2" element={<Navigate to="/audits" replace />} />
        <Route path="/audits2/*" element={<Navigate to="/audits" replace />} />

        {/* Legacy Audit Status Route Redirects */}
        <Route path="/audits/pending" element={<Navigate to="/audits?status=pending" replace />} />
        <Route path="/audits/pending/*" element={<Navigate to="/audits?status=pending" replace />} />
        <Route path="/audits/unscheduled" element={<Navigate to="/audits?status=unscheduled" replace />} />
        <Route path="/audits/unscheduled/*" element={<Navigate to="/audits?status=unscheduled" replace />} />
        <Route path="/audits/scheduled" element={<Navigate to="/audits?status=unassigned" replace />} />
        <Route path="/audits/scheduled/*" element={<Navigate to="/audits?status=unassigned" replace />} />
        <Route path="/audits/unassigned" element={<Navigate to="/audits?status=unassigned" replace />} />
        <Route path="/audits/unassigned/*" element={<Navigate to="/audits?status=unassigned" replace />} />
        <Route path="/audits/assigned" element={<Navigate to="/audits?status=assigned" replace />} />
        <Route path="/audits/assigned/*" element={<Navigate to="/audits?status=assigned" replace />} />
        <Route path="/audits/in-review" element={<Navigate to="/audits?status=in-review" replace />} />
        <Route path="/audits/in-review/*" element={<Navigate to="/audits?status=in-review" replace />} />
        <Route path="/audits/completed" element={<Navigate to="/audits?status=completed" replace />} />
        <Route path="/audits/completed/*" element={<Navigate to="/audits?status=completed" replace />} />
        <Route path="/audits/cancelled" element={<Navigate to="/audits?status=cancelled" replace />} />
        <Route path="/audits/cancelled/*" element={<Navigate to="/audits?status=cancelled" replace />} />

        {/* Backward compatibility redirects for billing */}
        <Route path="/audits/billing" element={<Navigate to="/billing" replace />} />
        <Route path="/audits/billing/:id" element={<PmBillingReviewPage />} />
        <Route path="/audits/billing/forClient/:clientId" element={<BillingShow />} />
        <Route path="/audits/completed-billing" element={<Navigate to="/billing?tab=approved" replace />} />
        <Route path="/audits/completed-billing/:id" element={<PmBillingReviewPage />} />
        <Route path="/audits/completed-billing/forClient/:clientId" element={<BillingShow />} />
      </CustomRoutes>
      {(permissions) => {
        if (permissions === "ROLE_BUSINESS_HEAD") {
          return (
            <>
              <Resource {...proformas}>
                <Route path=":proformaId/audits" element={<ProformaAuditsRedirect />} />
              </Resource>
              <Resource {...audits} options={{ label: "Retail Audits" }}>
                <Route path="rescheduling" element={<RescheduledAuditsPage />} />
                <Route path="rescheduled" element={<RescheduledAuditsPage />} />
                <Route path="changes-after-completion" element={<ChangesAfterCompletionPage />} />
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
              <Route path=":proformaId/audits" element={<ProformaAuditsRedirect />} />
            </Resource>
            <Resource {...audits}>
              <Route path="import" element={<ImportAuditsPage />} />
              <Route path="update" element={<UpdateAuditsPage />} />
              <Route path="rescheduling" element={<RescheduledAuditsPage />} />
              <Route path="rescheduled" element={<RescheduledAuditsPage />} />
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
