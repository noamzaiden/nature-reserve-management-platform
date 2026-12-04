import { useState } from 'react'
import { errorMessage } from '../api/client'
import { authApi } from '../api/endpoints'

const emptyLoginForm = { email: '', password: '' }
const emptySignupForm = { name: '', email: '', password: '' }

export default function LoginPage({ onSignedIn, notice }) {
  const [mode, setMode] = useState('login')
  const [loginForm, setLoginForm] = useState(emptyLoginForm)
  const [signupForm, setSignupForm] = useState(emptySignupForm)
  const [error, setError] = useState('')
  const [isSubmitting, setSubmitting] = useState(false)

  async function submit(event, request, fallbackMessage) {
    event.preventDefault()
    setError('')
    setSubmitting(true)
    try {
      const response = await request()
      onSignedIn(response.token)
    } catch (requestError) {
      setError(errorMessage(requestError, fallbackMessage))
      setSubmitting(false)
    }
  }

  return (
    <main className="shell shell-login">
      <section className="login-card">
        <p className="eyebrow">Reserve Control Platform</p>
        <h1>Secure sign in</h1>
        <p className="muted">Managers handle reserve events. The admin manages the static reserve catalog and assignments.</p>
        {notice ? <p className="status-note">{notice}</p> : null}
        <div className="auth-switch">
          <button type="button" className={mode === 'login' ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setMode('login')}>Sign in</button>
          <button type="button" className={mode === 'signup' ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setMode('signup')}>Sign up</button>
        </div>
        {mode === 'login' ? (
          <form className="login-form" onSubmit={(event) => submit(event, () => authApi.login(loginForm), 'Sign-in failed.')}>
            <label>Email<input type="email" autoComplete="email" value={loginForm.email} onChange={(event) => setLoginForm((current) => ({ ...current, email: event.target.value }))} required /></label>
            <label>Password<input type="password" autoComplete="current-password" value={loginForm.password} onChange={(event) => setLoginForm((current) => ({ ...current, password: event.target.value }))} required /></label>
            <button type="submit" disabled={isSubmitting}>{isSubmitting ? 'Signing in...' : 'Sign in'}</button>
          </form>
        ) : (
          <form className="login-form" onSubmit={(event) => submit(event, () => authApi.signup(signupForm), 'Sign-up failed.')}>
            <label>Full name<input type="text" autoComplete="name" value={signupForm.name} onChange={(event) => setSignupForm((current) => ({ ...current, name: event.target.value }))} required /></label>
            <label>Email<input type="email" autoComplete="email" value={signupForm.email} onChange={(event) => setSignupForm((current) => ({ ...current, email: event.target.value }))} required /></label>
            <label>Password<input type="password" autoComplete="new-password" minLength="8" maxLength="72" value={signupForm.password} onChange={(event) => setSignupForm((current) => ({ ...current, password: event.target.value }))} required /></label>
            <button type="submit" disabled={isSubmitting}>{isSubmitting ? 'Creating account...' : 'Create manager account'}</button>
          </form>
        )}
        {error ? <p className="error-banner">{error}</p> : null}
      </section>
    </main>
  )
}
