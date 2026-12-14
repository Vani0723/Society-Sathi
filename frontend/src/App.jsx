import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './auth.jsx'
import { LiveProvider } from './live.jsx'
import Layout from './components/Layout.jsx'
import Login from './pages/Login.jsx'
import Register from './pages/Register.jsx'
import Notifications from './pages/Notifications.jsx'
import ResidentHome from './pages/resident/ResidentHome.jsx'
import FindStaff from './pages/resident/FindStaff.jsx'
import Bookings from './pages/resident/Bookings.jsx'
import StaffHome from './pages/staff/StaffHome.jsx'
import Profile from './pages/Profile.jsx'
import SocietyPage from './pages/society/SocietyPage.jsx'
import GatePass from './pages/staff/GatePass.jsx'
import GateDesk from './pages/security/GateDesk.jsx'
import GateRegister from './pages/security/GateRegister.jsx'
import Pending from './pages/Pending.jsx'
import ForgotPassword from './pages/ForgotPassword.jsx'
import SetPassword from './pages/SetPassword.jsx'
import AdminHome from './pages/admin/AdminHome.jsx'
import AdminResidents from './pages/admin/AdminResidents.jsx'
import AdminGuards from './pages/admin/AdminGuards.jsx'
import AdminStaff from './pages/admin/AdminStaff.jsx'

const HOME = { RESIDENT: '/home', STAFF: '/work', SECURITY: '/gate', ADMIN: '/admin' }

export default function App() {
  const { user, loading } = useAuth()
  if (loading) return <div className="center muted">Loading…</div>

  if (!user) {
    return (
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route path="/forgot" element={<ForgotPassword />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    )
  }

  if (user.status !== 'ACTIVE') return <Pending />
  // Temporary password from the society office: set your own before anything else.
  if (user.mustChangePassword) return <SetPassword />

  return (
    <LiveProvider key={user.id}>
    <Routes>
      <Route element={<Layout />}>
        {user.role === 'RESIDENT' && (
          <>
            <Route path="/home" element={<ResidentHome />} />
            <Route path="/find" element={<FindStaff />} />
            <Route path="/bookings" element={<Bookings />} />
          </>
        )}
        {user.role === 'STAFF' && (
          <>
            <Route path="/work" element={<StaffHome />} />
            <Route path="/pass" element={<GatePass />} />
          </>
        )}
        {user.role === 'SECURITY' && (
          <>
            <Route path="/gate" element={<GateDesk />} />
            <Route path="/register-book" element={<GateRegister />} />
          </>
        )}
        {user.role === 'ADMIN' && (
          <>
            <Route path="/admin" element={<AdminHome />} />
            <Route path="/admin/residents" element={<AdminResidents />} />
            <Route path="/admin/guards" element={<AdminGuards />} />
            <Route path="/admin/staff" element={<AdminStaff />} />
            <Route path="/register-book" element={<GateRegister />} />
          </>
        )}
        <Route path="/profile" element={<Profile />} />
        <Route path="/society" element={<SocietyPage />} />
        <Route path="/notifications" element={<Notifications />} />
        <Route path="*" element={<Navigate to={HOME[user.role] ?? '/notifications'} replace />} />
      </Route>
    </Routes>
    </LiveProvider>
  )
}
