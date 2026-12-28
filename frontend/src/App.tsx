import { Navigate, Route, Routes } from 'react-router'
import { LoginPage } from './auth/LoginPage'
import { RequireLogin } from './auth/RequireLogin'
import { SignupPage } from './auth/SignupPage'
import { SkillsPage } from './skills/SkillsPage'

function App() {
  return (
    <main>
      <h1>Interview Prep</h1>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/signup" element={<SignupPage />} />
        <Route element={<RequireLogin />}>
          <Route path="/" element={<SkillsPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </main>
  )
}

export default App
