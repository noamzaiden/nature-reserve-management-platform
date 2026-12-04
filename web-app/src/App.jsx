import { useCallback, useEffect, useState } from 'react'
import { errorMessage, onUnauthorized, tokenSecondsLeft, tokenStore } from './api/client'
import { authApi } from './api/endpoints'
import AdminConsole from './admin/AdminConsole'
import LoginPage from './auth/LoginPage'
import ManagerWorkspace from './manager/ManagerWorkspace'

const SESSION_ENDED_MESSAGE = 'Your session has ended. Sign in again to continue.'

export default function App() {
  const [token, setToken] = useState(tokenStore.get)
  const [profile, setProfile] = useState(null)
  const [sessionMessage, setSessionMessage] = useState('')
  const [profileError, setProfileError] = useState('')

  const signOut = useCallback((message = '') => {
    tokenStore.clear()
    setToken('')
    setProfile(null)
    setProfileError('')
    setSessionMessage(message)
  }, [])

  useEffect(() => {
    onUnauthorized(() => signOut(SESSION_ENDED_MESSAGE))
  }, [signOut])

  const loadProfile = useCallback(() => {
    setProfileError('')
    authApi.me()
      .then(setProfile)
      .catch((error) => {
        if (error.response?.status !== 401) {
          setProfileError(errorMessage(error, 'Could not load your account.'))
        }
      })
  }, [])

  useEffect(() => {
    if (!token) {
      return undefined
    }

    // sign out when the token expires instead of failing on the next click
    const secondsLeft = tokenSecondsLeft(token)
    if (secondsLeft !== null && secondsLeft <= 0) {
      signOut(SESSION_ENDED_MESSAGE)
      return undefined
    }
    const expiryTimer = secondsLeft === null ? null : window.setTimeout(() => signOut(SESSION_ENDED_MESSAGE), secondsLeft * 1000)

    loadProfile()
    return () => window.clearTimeout(expiryTimer)
  }, [token, loadProfile, signOut])

  // rangers work from the mobile app, so a ranger session never opens the dashboard
  useEffect(() => {
    if (profile?.role === 'RANGER') {
      signOut('Rangers sign in from the mobile app.')
    }
  }, [profile, signOut])

  function handleSignedIn(newToken) {
    tokenStore.set(newToken)
    setSessionMessage('')
    setToken(newToken)
  }

  if (!token) {
    return <LoginPage onSignedIn={handleSignedIn} notice={sessionMessage} />
  }

  if (!profile || profile.role === 'RANGER') {
    return (
      <main className="auth-panel" style={{ minHeight: '100vh' }}>
        <div className="auth-form">
          {profileError ? (
            <>
              <p className="form-error" role="alert">{profileError}</p>
              <div className="form-actions">
                <button type="button" className="btn btn-secondary" onClick={() => signOut()}>Sign out</button>
                <button type="button" className="btn btn-primary" onClick={loadProfile}>Try again</button>
              </div>
            </>
          ) : <p className="muted" style={{ textAlign: 'center' }}>Loading your workspace...</p>}
        </div>
      </main>
    )
  }

  if (profile.role === 'ADMIN') {
    return <AdminConsole profile={profile} onSignOut={() => signOut()} />
  }
  return <ManagerWorkspace profile={profile} onSignOut={() => signOut()} />
}
