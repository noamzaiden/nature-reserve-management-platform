import { useState } from 'react'
import { errorMessage } from '../api/client'
import { authApi } from '../api/endpoints'
import Icon from '../components/Icon'
import { SegmentedControl } from '../components/ui'

const emptyLoginForm = { email: '', password: '' }
const emptySignupForm = { name: '', email: '', password: '' }

const FEATURES = [
  ['map', 'Live map of hazards and points of interest in every reserve'],
  ['traveler', 'Reports from travelers arrive with photos and exact location'],
  ['eye', 'Publish alerts to the traveler app with one click']
]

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
      // rangers work from the mobile app; this dashboard is for staff
      if (response.role === 'RANGER') {
        setError('Rangers sign in from the mobile app. This dashboard is for reserve managers and administrators.')
        setSubmitting(false)
        return
      }
      onSignedIn(response.token)
    } catch (requestError) {
      setError(errorMessage(requestError, fallbackMessage))
      setSubmitting(false)
    }
  }

  function switchMode(nextMode) {
    setMode(nextMode)
    setError('')
  }

  return (
    <div className="auth-page">
      <section className="auth-hero">
        <div className="brand">
          <span className="brand-mark"><Icon name="reserves" size={20} /></span>
          <div><strong>Reserve Control</strong><small>Nature reserve operations</small></div>
        </div>
        <div>
          <h1>Keep every trail safe and every visitor informed.</h1>
          <p>One place for reserve managers to track hazards, respond to traveler reports, and keep the public app up to date.</p>
          <ul className="auth-features">
            {FEATURES.map(([icon, text]) => <li key={icon}><Icon name={icon} size={20} />{text}</li>)}
          </ul>
        </div>
        <svg className="auth-ridge" viewBox="0 0 800 180" preserveAspectRatio="none" aria-hidden="true"><path d="M0 180V120l90-50 70 40 110-80 90 60 80-30 120 70 90-40 150 60v30Z" fill="currentColor" /></svg>
      </section>

      <section className="auth-panel">
        <div className="auth-form">
          <div>
            <h2>{mode === 'login' ? 'Sign in' : 'Create a manager account'}</h2>
            <p className="muted">{mode === 'login' ? 'Use the account your administrator gave you.' : 'After signing up, request access to a reserve.'}</p>
          </div>
          <SegmentedControl label="Account" value={mode} onChange={switchMode} options={[['login', 'Sign in'], ['signup', 'Sign up']]} />
          {notice ? <p className="form-notice">{notice}</p> : null}

          {mode === 'login' ? (
            <form className="stack" onSubmit={(event) => submit(event, () => authApi.login(loginForm), 'Sign-in failed.')}>
              <label className="field">Email<input type="email" autoComplete="email" value={loginForm.email} onChange={(event) => setLoginForm((current) => ({ ...current, email: event.target.value }))} required /></label>
              <label className="field">Password<input type="password" autoComplete="current-password" value={loginForm.password} onChange={(event) => setLoginForm((current) => ({ ...current, password: event.target.value }))} required /></label>
              {error ? <p className="form-error" role="alert">{error}</p> : null}
              <button type="submit" className="btn btn-primary btn-block" disabled={isSubmitting}>{isSubmitting ? 'Signing in...' : 'Sign in'}</button>
            </form>
          ) : (
            <form className="stack" onSubmit={(event) => submit(event, () => authApi.signup(signupForm), 'Sign-up failed.')}>
              <label className="field">Full name<input type="text" autoComplete="name" value={signupForm.name} onChange={(event) => setSignupForm((current) => ({ ...current, name: event.target.value }))} required /></label>
              <label className="field">Email<input type="email" autoComplete="email" value={signupForm.email} onChange={(event) => setSignupForm((current) => ({ ...current, email: event.target.value }))} required /></label>
              <label className="field">Password<input type="password" autoComplete="new-password" minLength="8" maxLength="72" value={signupForm.password} onChange={(event) => setSignupForm((current) => ({ ...current, password: event.target.value }))} required /><span className="field-hint">At least 8 characters.</span></label>
              {error ? <p className="form-error" role="alert">{error}</p> : null}
              <button type="submit" className="btn btn-primary btn-block" disabled={isSubmitting}>{isSubmitting ? 'Creating account...' : 'Create account'}</button>
            </form>
          )}
        </div>
      </section>
    </div>
  )
}
