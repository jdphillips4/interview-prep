import { Navigate, Route, Routes } from 'react-router'
import { AccountPage } from './account/AccountPage'
import { LoginPage } from './auth/LoginPage'
import { RequireLogin } from './auth/RequireLogin'
import { SignupPage } from './auth/SignupPage'
import { NewCardPage } from './cards/NewCardPage'
import { JobPage } from './jobs/JobPage'
import { JobsPage } from './jobs/JobsPage'
import { NewJobPage } from './jobs/NewJobPage'
import { ResumePage } from './resume/ResumePage'
import { ReviewPage } from './review/ReviewPage'
import { SkillsPage } from './skills/SkillsPage'

function App() {
  return (
    <main>
      <h1>Interview Prep</h1>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/signup" element={<SignupPage />} />
        <Route element={<RequireLogin />}>
          <Route path="/" element={<JobsPage />} />
          <Route path="/jobs/new" element={<NewJobPage />} />
          <Route path="/jobs/:jobId" element={<JobPage />} />
          <Route path="/review" element={<ReviewPage />} />
          <Route path="/cards/new" element={<NewCardPage />} />
          <Route path="/resume" element={<ResumePage />} />
          <Route path="/skills" element={<SkillsPage />} />
          <Route path="/account" element={<AccountPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </main>
  )
}

export default App
