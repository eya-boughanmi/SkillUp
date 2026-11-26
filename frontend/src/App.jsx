import { lazy, Suspense } from "react";
import { Routes, Route, Navigate } from "react-router";
import { Loader } from "./components/ui";

import PublicLayout from "./layouts/PublicLayout";
import ScrollToTop from "./components/ScrollToTop";
import ProtectedRoute from "./components/ProtectedRoute";
import WorkspaceLayout from "./components/workspace/WorkspaceLayout";

import Home from "./pages/public/Home";
import About from "./pages/public/About";
import Jobs from "./pages/public/Jobs";
import HowItWorks from "./pages/public/HowItWorks";
import PublicPassport from "./pages/public/PublicPassport";
import DesignSystemPreview from "./pages/DesignSystemPreview";
import Login from "./pages/Login";
import Register from "./pages/Register";
const AccountSettings = lazy(() => import("./pages/shared/AccountSettings"));

const CandidateDashboard = lazy(() => import("./pages/candidate/CandidateDashboard"));
const FindJobs = lazy(() => import("./pages/candidate/FindJobs"));
const JobDetails = lazy(() => import("./pages/candidate/JobDetails"));
const MyApplications = lazy(() => import("./pages/candidate/MyApplications"));
const SavedJobs = lazy(() => import("./pages/candidate/SavedJobs"));
const MyProfile = lazy(() => import("./pages/candidate/MyProfile"));
const SkillPassport = lazy(() => import("./pages/candidate/SkillPassport"));
const Assessment = lazy(() => import("./pages/candidate/Assessment"));

const RecruiterDashboard = lazy(() => import("./pages/recruiter/RecruiterDashboard"));
const RecruiterJobs = lazy(() => import("./pages/recruiter/RecruiterJobs"));
const RecruiterApplications = lazy(() => import("./pages/recruiter/RecruiterApplications"));
const RecruiterApplicationDetail = lazy(() => import("./pages/recruiter/RecruiterApplicationDetail"));
const RecruiterCandidates = lazy(() => import("./pages/recruiter/RecruiterCandidates"));
const RecruiterCompany = lazy(() => import("./pages/recruiter/RecruiterCompany"));

const AdminDashboard = lazy(() => import("./pages/admin/AdminDashboard"));
const AdminUsers = lazy(() => import("./pages/admin/AdminUsers"));
const AdminVerifications = lazy(() => import("./pages/admin/AdminVerifications"));
const AdminCompanies = lazy(() => import("./pages/admin/AdminCompanies"));
const AdminJobs = lazy(() => import("./pages/admin/AdminJobs"));
const AdminTaxonomy = lazy(() => import("./pages/admin/AdminTaxonomy"));
const AdminAssessment = lazy(() => import("./pages/admin/AdminAssessment"));

function App() {
  return (
    <>
      <ScrollToTop />
      <Suspense fallback={<Loader text="Loading SkillUp..." />}>
      <Routes>
        {/* PUBLIC PAGES */}
        <Route element={<PublicLayout />}>
          <Route path="/" element={<Home />} />
          <Route path="/jobs" element={<Jobs />} />
          <Route path="/how-it-works" element={<HowItWorks />} />
          <Route path="/about" element={<About />} />
        </Route>
        <Route path="/passport/:token" element={<PublicPassport />} />
        <Route path="/design-system" element={<DesignSystemPreview />} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />

        {/* CANDIDATE */}
        <Route element={<ProtectedRoute role="CANDIDATE" />}>
          <Route element={<WorkspaceLayout role="CANDIDATE" />}>
            <Route path="/candidate/dashboard" element={<CandidateDashboard />} />
            <Route path="/candidate/jobs" element={<FindJobs />} />
            <Route path="/candidate/jobs/:id" element={<JobDetails />} />
            <Route path="/candidate/applications" element={<MyApplications />} />
            <Route path="/candidate/saved-jobs" element={<SavedJobs />} />
            <Route path="/candidate/profile" element={<MyProfile />} />
            <Route path="/candidate/passport" element={<SkillPassport />} />
            <Route path="/candidate/assessment" element={<Assessment />} />
            <Route path="/candidate/settings" element={<AccountSettings />} />
          </Route>
        </Route>

        {/* RECRUITER */}
        <Route element={<ProtectedRoute role="RECRUITER" />}>
          <Route element={<WorkspaceLayout role="RECRUITER" />}>
            <Route path="/recruiter/dashboard" element={<RecruiterDashboard />} />
            <Route path="/recruiter/jobs" element={<RecruiterJobs />} />
            <Route path="/recruiter/applications" element={<RecruiterApplications />} />
            <Route path="/recruiter/applications/:id" element={<RecruiterApplicationDetail />} />
            <Route path="/recruiter/candidates" element={<RecruiterCandidates />} />
            <Route path="/recruiter/company" element={<RecruiterCompany />} />
            <Route path="/recruiter/settings" element={<AccountSettings />} />
          </Route>
        </Route>

        {/* ADMIN */}
        <Route element={<ProtectedRoute role="ADMIN" />}>
          <Route element={<WorkspaceLayout role="ADMIN" />}>
            <Route path="/admin/dashboard" element={<AdminDashboard />} />
            <Route path="/admin/users" element={<AdminUsers />} />
            <Route path="/admin/verifications" element={<AdminVerifications />} />
            <Route path="/admin/companies" element={<AdminCompanies />} />
            <Route path="/admin/jobs" element={<AdminJobs />} />
            <Route path="/admin/taxonomy" element={<AdminTaxonomy />} />
            <Route path="/admin/assessment" element={<AdminAssessment />} />
            <Route path="/admin/settings" element={<AccountSettings />} />
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
      </Suspense>
    </>
  );
}

export default App;
