import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import './App.css'
import { request } from './api'
import LessonQuizPanel from './LessonQuizPanel'
import PracticePanel from './PracticePanel'
import TeacherPerformancePanel from './TeacherPerformancePanel'
import {
  EMPTY_RECORDS,
  displayValue,
  initialFormValue,
  resources,
  resourcesForRole,
  valueAtPath,
} from './appData'

const THEME_STORAGE_KEY = 'adaptilearn-theme'

function AppShell() {
  const [currentUser, setCurrentUser] = useState(undefined)
  const [authError, setAuthError] = useState('')
  const [showWorkspace, setShowWorkspace] = useState(false)
  const [theme, setTheme] = useState(() => (
    window.localStorage.getItem(THEME_STORAGE_KEY) === 'dark' ? 'dark' : 'light'
  ))

  useLayoutEffect(() => {
    document.documentElement.dataset.theme = theme
    window.localStorage.setItem(THEME_STORAGE_KEY, theme)
  }, [theme])

  useEffect(() => {
    let cancelled = false
    request('/auth/me')
      .then((user) => {
        if (!cancelled) setCurrentUser(user)
      })
      .catch((error) => {
        if (cancelled) return
        if (error.status !== 401) setAuthError(error.message)
        setCurrentUser(null)
      })
    return () => { cancelled = true }
  }, [])

  const logout = async () => {
    try {
      await request('/auth/logout', { method: 'POST' })
      setCurrentUser(null)
      setShowWorkspace(false)
      setAuthError('')
    } catch (error) {
      setAuthError(error.message)
    }
  }

  if (currentUser === undefined) {
    return <main className="auth-page"><p role="status">Checking your account...</p></main>
  }

  if (!currentUser) {
    return <AuthPage initialError={authError} onAuthenticated={setCurrentUser} />
  }

  if (!showWorkspace) {
    return (
      <AuthenticatedLanding
        user={currentUser}
        error={authError}
        onContinue={() => setShowWorkspace(true)}
        onAccountChanged={(user) => {
          setCurrentUser(user)
          setAuthError('')
        }}
        onLogout={logout}
      />
    )
  }

  return <Workspace key={currentUser.id} currentUser={currentUser} logoutError={authError} theme={theme} onToggleTheme={() => {
    setTheme((currentTheme) => currentTheme === 'dark' ? 'light' : 'dark')
  }} onLogout={logout} onAccountChanged={(user) => {
    setCurrentUser(user)
    setAuthError('')
  }} />
}

function AuthPage({ initialError, onAuthenticated }) {
  const [mode, setMode] = useState('login')
  const [firstName, setFirstName] = useState('')
  const [lastName, setLastName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [role, setRole] = useState('STUDENT')
  const [error, setError] = useState(initialError)
  const [fieldErrors, setFieldErrors] = useState({})
  const [saving, setSaving] = useState(false)
  const [rememberedAccounts, setRememberedAccounts] = useState([])
  const [rememberedAccountsLoading, setRememberedAccountsLoading] = useState(true)
  const [rememberedAccountsError, setRememberedAccountsError] = useState('')
  const [rememberedAccountsLoadFailed, setRememberedAccountsLoadFailed] = useState(false)
  const [rememberedAccountsReloadKey, setRememberedAccountsReloadKey] = useState(0)
  const [rememberedLoginId, setRememberedLoginId] = useState(null)
  const [forgettingAccountId, setForgettingAccountId] = useState(null)
  const [showPasswordLogin, setShowPasswordLogin] = useState(false)

  useEffect(() => {
    let cancelled = false
    request('/auth/remembered-accounts')
      .then((accounts) => {
        if (cancelled) return
        setRememberedAccounts(accounts)
        setShowPasswordLogin(accounts.length === 0)
      })
      .catch((loadError) => {
        if (cancelled) return
        setRememberedAccountsError(loadError.status === 401
          ? 'The server rejected the saved-account request. Restart the AdaptiLearn backend, then retry, or use another account.'
          : loadError.message)
        setRememberedAccountsLoadFailed(true)
      })
      .finally(() => {
        if (!cancelled) setRememberedAccountsLoading(false)
      })
    return () => { cancelled = true }
  }, [rememberedAccountsReloadKey])

  const changeField = (key, setter) => (event) => {
    setter(event.target.value)
    setFieldErrors((current) => {
      const next = { ...current }
      delete next[key]
      return next
    })
  }

  const submit = async (event) => {
    event.preventDefault()
    setSaving(true)
    setError('')
    setFieldErrors({})
    let registered = false
    try {
      if (mode === 'register') {
        await request('/users/register', {
          method: 'POST',
          body: JSON.stringify({
            firstName: firstName.trim(),
            lastName: lastName.trim(),
            email: email.trim(),
            password,
            role,
          }),
        })
        registered = true
      }
      const user = await request('/users/login', {
        method: 'POST',
        body: JSON.stringify({ email: email.trim(), password }),
      })
      onAuthenticated(user)
    } catch (submitError) {
      setError(registered
        ? `Your account was created, but automatic sign-in failed. ${submitError.message}`
        : submitError.message)
      setFieldErrors(submitError.fieldErrors ?? {})
    } finally {
      setSaving(false)
    }
  }

  const signInRememberedAccount = async (account) => {
    setRememberedLoginId(account.id)
    setRememberedAccountsError('')
    try {
      const user = await request('/auth/remembered-login', {
        method: 'POST',
        body: JSON.stringify({ userId: account.id }),
      })
      onAuthenticated(user)
    } catch (loginError) {
      setRememberedAccountsError(loginError.message)
      if (loginError.status === 404) {
        try {
          const accounts = await request('/auth/remembered-accounts')
          setRememberedAccounts(accounts)
          if (accounts.length === 0) setShowPasswordLogin(true)
        } catch (loadError) {
          setRememberedAccountsError(loadError.message)
        }
      }
    } finally {
      setRememberedLoginId(null)
    }
  }

  const forgetRememberedAccount = async (account) => {
    setForgettingAccountId(account.id)
    setRememberedAccountsError('')
    try {
      await request(`/auth/remembered-accounts/${account.id}`, { method: 'DELETE' })
      const remainingAccounts = rememberedAccounts.filter(({ id }) => id !== account.id)
      setRememberedAccounts(remainingAccounts)
      if (remainingAccounts.length === 0) setShowPasswordLogin(true)
    } catch (forgetError) {
      setRememberedAccountsError(forgetError.message)
    } finally {
      setForgettingAccountId(null)
    }
  }

  const isRegistering = mode === 'register'
  return (
    <main className="auth-page">
      <section className="auth-card" aria-labelledby="auth-title">
        <div className="auth-brand">
          <span className="brand-mark" aria-hidden="true"><img src="/adaptilearn-logo.svg" alt="" /></span>
          <span>AdaptiLearn</span>
        </div>
        {rememberedAccountsLoading ? (
          <>
            <p className="eyebrow">WELCOME BACK</p>
            <h1 id="auth-title">Checking saved accounts.</h1>
            <p className="auth-description">Looking for accounts remembered on this browser.</p>
            <p className="remembered-account-loading" role="status">Loading accounts...</p>
          </>
        ) : rememberedAccountsLoadFailed && !showPasswordLogin ? (
          <>
            <p className="eyebrow">WELCOME BACK</p>
            <h1 id="auth-title">Choose an account.</h1>
            <p className="auth-description">Saved accounts could not be loaded from this browser.</p>
            {rememberedAccountsError && <div className="alert alert-error" role="alert">{rememberedAccountsError}</div>}
            <button
              type="button"
              className="button button-primary auth-submit"
              onClick={() => {
                setRememberedAccountsLoading(true)
                setRememberedAccountsError('')
                setRememberedAccountsLoadFailed(false)
                setRememberedAccountsReloadKey((current) => current + 1)
              }}
            >
              Try again
            </button>
            <p className="auth-switch">
              <button
                type="button"
                className="text-button"
                onClick={() => {
                  setRememberedAccountsError('')
                  setShowPasswordLogin(true)
                }}
              >
                Use another account
              </button>
            </p>
          </>
        ) : rememberedAccounts.length > 0 && !showPasswordLogin ? (
          <>
            <p className="eyebrow">WELCOME BACK</p>
            <h1 id="auth-title">Choose an account.</h1>
            <p className="auth-description">Select a saved account to continue without entering its password.</p>
            {error && <div className="alert alert-error" role="alert">{error}</div>}
            {rememberedAccountsError && <div className="alert alert-error" role="alert">{rememberedAccountsError}</div>}
            <div className="remembered-account-list">
              {rememberedAccounts.map((account) => (
                <div className="remembered-account-row" key={account.id}>
                  <button
                    type="button"
                    className="remembered-account-choice"
                    disabled={rememberedLoginId !== null || forgettingAccountId !== null}
                    onClick={() => signInRememberedAccount(account)}
                  >
                    <strong>{account.fullName}</strong>
                    <small>{account.email}</small>
                    {rememberedLoginId === account.id && <small role="status">Signing in...</small>}
                  </button>
                  <button
                    type="button"
                    className="text-button remembered-account-forget"
                    disabled={rememberedLoginId !== null || forgettingAccountId !== null}
                    onClick={() => forgetRememberedAccount(account)}
                  >
                    {forgettingAccountId === account.id ? 'Forgetting...' : 'Forget'}
                  </button>
                </div>
              ))}
            </div>
            <p className="remembered-account-notice">
              Saved accounts stay available on this browser for up to 30 days. Anyone with access to this browser may sign in. Use Forget to remove an account.
            </p>
            <p className="auth-switch">
              <button type="button" className="text-button" onClick={() => setShowPasswordLogin(true)}>
                Use another account
              </button>
            </p>
          </>
        ) : (
          <>
            <p className="eyebrow">{isRegistering ? 'CREATE YOUR ACCOUNT' : 'WELCOME BACK'}</p>
            <h1 id="auth-title">{isRegistering ? 'Start learning together.' : 'Sign in to continue.'}</h1>
            <p className="auth-description">Use your AdaptiLearn account to access your learning workspace.</p>
            {error && <div className="alert alert-error" role="alert">{error}</div>}
            {rememberedAccountsError && <div className="alert alert-error" role="alert">{rememberedAccountsError}</div>}
            <form className="auth-form" onSubmit={submit}>
              {isRegistering && (
                <>
                  <label htmlFor="auth-first-name">First name</label>
                  <input
                    id="auth-first-name"
                    autoComplete="given-name"
                    required
                    maxLength={100}
                    value={firstName}
                    aria-invalid={Boolean(fieldErrors.firstName)}
                    aria-describedby={fieldErrors.firstName ? 'auth-first-name-error' : undefined}
                    onChange={changeField('firstName', setFirstName)}
                  />
                  {fieldErrors.firstName && <small id="auth-first-name-error" className="field-error" role="alert">{fieldErrors.firstName}</small>}
                  <label htmlFor="auth-last-name">Last name</label>
                  <input
                    id="auth-last-name"
                    autoComplete="family-name"
                    required
                    maxLength={100}
                    value={lastName}
                    aria-invalid={Boolean(fieldErrors.lastName)}
                    aria-describedby={fieldErrors.lastName ? 'auth-last-name-error' : undefined}
                    onChange={changeField('lastName', setLastName)}
                  />
                  {fieldErrors.lastName && <small id="auth-last-name-error" className="field-error" role="alert">{fieldErrors.lastName}</small>}
                </>
              )}
              <label htmlFor="auth-email">Email</label>
              <input
                id="auth-email"
                type="email"
                autoComplete="email"
                required
                maxLength={254}
                value={email}
                aria-invalid={Boolean(fieldErrors.email)}
                aria-describedby={fieldErrors.email ? 'auth-email-error' : undefined}
                onChange={changeField('email', setEmail)}
              />
              {fieldErrors.email && <small id="auth-email-error" className="field-error" role="alert">{fieldErrors.email}</small>}
              <label htmlFor="auth-password">Password</label>
              <input
                id="auth-password"
                type={showPassword ? 'text' : 'password'}
                autoComplete={isRegistering ? 'new-password' : 'current-password'}
                required
                minLength={isRegistering ? 8 : undefined}
                maxLength={isRegistering ? 72 : undefined}
                value={password}
                aria-invalid={Boolean(fieldErrors.password)}
                aria-describedby={fieldErrors.password ? 'auth-password-error' : undefined}
                onChange={changeField('password', setPassword)}
              />
              {fieldErrors.password && <small id="auth-password-error" className="field-error" role="alert">{fieldErrors.password}</small>}
              <label className="show-password-toggle">
                <input type="checkbox" checked={showPassword} onChange={(event) => setShowPassword(event.target.checked)} />
                Show password
              </label>
              {isRegistering && (
                <>
                  <label htmlFor="auth-role">Account type</label>
                  <select
                    id="auth-role"
                    value={role}
                    aria-invalid={Boolean(fieldErrors.role)}
                    aria-describedby={fieldErrors.role ? 'auth-role-error' : undefined}
                    onChange={changeField('role', setRole)}
                  >
                    <option value="STUDENT">Student</option>
                    <option value="TEACHER">Teacher</option>
                  </select>
                  {fieldErrors.role && <small id="auth-role-error" className="field-error" role="alert">{fieldErrors.role}</small>}
                </>
              )}
              <button type="submit" className="button button-primary auth-submit" disabled={saving}>
                {saving ? 'Please wait...' : isRegistering ? 'Create account' : 'Log in'}
              </button>
            </form>
            <p className="auth-switch">
              {isRegistering ? 'Already have an account?' : 'New to AdaptiLearn?'}
              {' '}
              <button className="text-button" type="button" onClick={() => { setMode(isRegistering ? 'login' : 'register'); setError(''); setFieldErrors({}) }}>
                {isRegistering ? 'Log in' : 'Create an account'}
              </button>
            </p>
            {rememberedAccounts.length > 0 && (
              <p className="auth-switch">
                <button type="button" className="text-button" onClick={() => {
                  setMode('login')
                  setShowPasswordLogin(false)
                  setError('')
                }}>
                  Choose a saved account
                </button>
              </p>
            )}
          </>
        )}
      </section>
    </main>
  )
}

function AuthenticatedLanding({ user, error, onContinue, onLogout, onAccountChanged }) {
  const roleLabel = user.role === 'TEACHER' ? 'Teacher' : 'Student'
  return (
    <main className="auth-page">
      <section className="auth-card auth-welcome" aria-labelledby="welcome-title">
        <div className="auth-brand">
          <span className="brand-mark" aria-hidden="true"><img src="/adaptilearn-logo.svg" alt="" /></span>
          <span>AdaptiLearn</span>
        </div>
        <p className="eyebrow">{roleLabel.toUpperCase()} ACCOUNT</p>
        <h1 id="welcome-title">Welcome, {user.fullName}.</h1>
        <p className="auth-description">You are signed in as a {roleLabel.toLowerCase()}.</p>
        {error && <div className="alert alert-error" role="alert">{error}</div>}
        <div className="auth-actions">
          <button className="button button-primary" onClick={onContinue}>Continue to workspace</button>
          <AccountMenu currentUser={user} onAccountChanged={onAccountChanged} onLogout={onLogout} />
        </div>
      </section>
    </main>
  )
}

function AccountMenu({ currentUser, onAccountChanged, onLogout }) {
  const [menuOpen, setMenuOpen] = useState(false)
  const [accountDialogOpen, setAccountDialogOpen] = useState(false)
  const [addAccountOpen, setAddAccountOpen] = useState(false)
  const [accounts, setAccounts] = useState([])
  const [loading, setLoading] = useState(false)
  const [switchingEmail, setSwitchingEmail] = useState('')
  const [error, setError] = useState('')
  const menuRef = useRef(null)

  useEffect(() => {
    if (!menuOpen) return undefined

    const closeOnOutsideClick = (event) => {
      if (!menuRef.current?.contains(event.target)) setMenuOpen(false)
    }
    const closeOnEscape = (event) => {
      if (event.key === 'Escape') setMenuOpen(false)
    }
    document.addEventListener('mousedown', closeOnOutsideClick)
    document.addEventListener('keydown', closeOnEscape)
    return () => {
      document.removeEventListener('mousedown', closeOnOutsideClick)
      document.removeEventListener('keydown', closeOnEscape)
    }
  }, [menuOpen])

  const loadAccounts = async () => {
    setLoading(true)
    setError('')
    try {
      const [sessionAccounts, rememberedAccounts] = await Promise.all([
        request('/auth/accounts'),
        request('/auth/remembered-accounts'),
      ])
      const sessionAccountIds = new Set(sessionAccounts.map(({ id }) => id))
      setAccounts([
        ...sessionAccounts,
        ...rememberedAccounts
          .filter(({ id }) => !sessionAccountIds.has(id))
          .map((account) => ({ ...account, remembered: true })),
      ])
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setLoading(false)
    }
  }

  const openAccountDialog = () => {
    setMenuOpen(false)
    setAccountDialogOpen(true)
    loadAccounts()
  }

  const switchAccount = async (account) => {
    if (account.id === currentUser.id) {
      setAccountDialogOpen(false)
      return
    }
    setSwitchingEmail(account.email)
    setError('')
    try {
      const rememberedAccount = account.remembered
      const user = await request(rememberedAccount ? '/auth/remembered-login' : '/auth/switch', {
        method: 'POST',
        body: JSON.stringify(rememberedAccount ? { userId: account.id } : { email: account.email }),
      })
      setAccountDialogOpen(false)
      onAccountChanged(user)
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setSwitchingEmail('')
    }
  }

  const beginAddAccount = () => {
    setAccountDialogOpen(false)
    setMenuOpen(false)
    setAddAccountOpen(true)
  }

  return (
    <>
      <div className="account-menu" ref={menuRef}>
        <button
          type="button"
          className="account-menu-trigger"
          aria-haspopup="menu"
          aria-expanded={menuOpen}
          onClick={() => setMenuOpen((open) => !open)}
        >
          <span className="account-menu-current">{currentUser.fullName}<small>{currentUser.email}</small></span>
          <span aria-hidden="true">{menuOpen ? '▴' : '▾'}</span>
        </button>
        {menuOpen && (
          <div className="account-menu-dropdown" role="menu">
            <button type="button" role="menuitem" onClick={openAccountDialog}>Switch account</button>
            <button type="button" role="menuitem" onClick={beginAddAccount}>Add account</button>
            <button type="button" role="menuitem" onClick={() => {
              setMenuOpen(false)
              onLogout()
            }}>Log out</button>
          </div>
        )}
      </div>

      {accountDialogOpen && createPortal(
        <div className="modal-backdrop" onMouseDown={(event) => {
          if (event.target === event.currentTarget) setAccountDialogOpen(false)
        }}>
          <section className="form-dialog account-dialog" role="dialog" aria-modal="true" aria-labelledby="account-dialog-title">
            <header className="dialog-heading">
              <div>
                <p className="eyebrow">ACCOUNTS ON THIS BROWSER</p>
                <h2 id="account-dialog-title">Switch account</h2>
              </div>
              <button type="button" className="close-button" aria-label="Close" onClick={() => setAccountDialogOpen(false)}>×</button>
            </header>
            <div className="account-dialog-body">
              <p>Choose an account signed in during this session or saved on this browser.</p>
              <div className="account-add-row">
                <span>Have another account?</span>
                <button type="button" className="button button-quiet" onClick={beginAddAccount}>Add account</button>
              </div>
              {error && <div className="alert alert-error" role="alert">{error}</div>}
              {loading ? (
                <p className="account-loading" role="status">Loading accounts...</p>
              ) : (
                <div className="account-choice-list">
                  {accounts.map((account) => (
                    <button
                      type="button"
                      className="account-choice"
                      key={account.id}
                      disabled={switchingEmail !== ''}
                      onClick={() => switchAccount(account)}
                    >
                      <span>{account.fullName}</span>
                      <small>{account.email}</small>
                      {switchingEmail === account.email && <small role="status">Switching...</small>}
                      {account.id === currentUser.id && <small>Currently active</small>}
                    </button>
                  ))}
                  {!accounts.length && !error && <p className="account-loading">No other accounts are available yet.</p>}
                </div>
              )}
            </div>
            <div className="dialog-actions">
              <button type="button" className="button button-quiet" onClick={() => setAccountDialogOpen(false)}>Cancel</button>
            </div>
          </section>
        </div>,
        document.body,
      )}

      {addAccountOpen && createPortal(
        <AddAccountDialog
          onCancel={() => setAddAccountOpen(false)}
          onAuthenticated={(user) => {
            setAddAccountOpen(false)
            onAccountChanged(user)
          }}
        />,
        document.body,
      )}
    </>
  )
}

function AddAccountDialog({ onCancel, onAuthenticated }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const submit = async (event) => {
    event.preventDefault()
    setSaving(true)
    setError('')
    try {
      const user = await request('/users/login', {
        method: 'POST',
        body: JSON.stringify({ email: email.trim(), password }),
      })
      onAuthenticated(user)
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="modal-backdrop" onMouseDown={(event) => {
      if (event.target === event.currentTarget && !saving) onCancel()
    }}>
      <section className="auth-card add-account-card" role="dialog" aria-modal="true" aria-labelledby="add-account-title">
        <button type="button" className="close-button account-login-close" aria-label="Cancel adding account" disabled={saving} onClick={onCancel}>×</button>
        <div className="auth-brand">
          <span className="brand-mark" aria-hidden="true"><img src="/adaptilearn-logo.svg" alt="" /></span>
          <span>AdaptiLearn</span>
        </div>
        <p className="eyebrow">ADD TO THIS SESSION</p>
        <h1 id="add-account-title">Sign in to another account.</h1>
        <p className="auth-description">Sign in once to add an account. You can then switch between signed-in accounts without logging in again.</p>
        {error && <div className="alert alert-error" role="alert">{error}</div>}
        <form className="auth-form" onSubmit={submit}>
          <label htmlFor="add-account-email">Email</label>
          <input
            id="add-account-email"
            type="email"
            autoComplete="email"
            required
            maxLength={254}
            value={email}
            onChange={(event) => setEmail(event.target.value)}
          />
          <label htmlFor="add-account-password">Password</label>
          <input
            id="add-account-password"
            type={showPassword ? 'text' : 'password'}
            autoComplete="current-password"
            required
            value={password}
            onChange={(event) => setPassword(event.target.value)}
          />
          <label className="show-password-toggle">
            <input type="checkbox" checked={showPassword} onChange={(event) => setShowPassword(event.target.checked)} />
            Show password
          </label>
          <button type="submit" className="button button-primary auth-submit" disabled={saving}>
            {saving ? 'Please wait...' : 'Log in'}
          </button>
        </form>
        <p className="auth-switch">
          <button type="button" className="text-button" disabled={saving} onClick={onCancel}>Cancel</button>
        </p>
      </section>
    </div>
  )
}

function newQuizQuestionDraft(difficulty = 'MEDIUM') {
  return {
    text: '',
    optionsText: '',
    correctAnswer: '',
    difficulty,
    skillTag: '',
    gradeBand: '',
  }
}

function questionOptions(optionsText) {
  return optionsText.split('\n').map((option) => option.trim()).filter(Boolean)
}

const quizDifficultyLabels = {
  EASY: 'Foundation',
  MEDIUM: 'Growing',
  HARD: 'Challenge',
}

function Workspace({ currentUser, logoutError, theme, onToggleTheme, onLogout, onAccountChanged }) {
  const [records, setRecords] = useState({})
  const [activeKey, setActiveKey] = useState('dashboard')
  const [search, setSearch] = useState('')
  const [modal, setModal] = useState(null)
  const [form, setForm] = useState({})
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [connectionError, setConnectionError] = useState('')
  const [connectionPageError, setConnectionPageError] = useState('')
  const [notice, setNotice] = useState('')
  const [questions, setQuestions] = useState([])
  const [quizQuestionDrafts, setQuizQuestionDrafts] = useState([])
  const [quizDifficultyTab, setQuizDifficultyTab] = useState('EASY')
  const [lessonPdfFile, setLessonPdfFile] = useState(null)
  const [removeLessonPdf, setRemoveLessonPdf] = useState(false)
  const [lessonPdfInputKey, setLessonPdfInputKey] = useState(0)
  const visibleResources = useMemo(() => resourcesForRole(currentUser.role), [currentUser.role])

  const reportError = useCallback((requestError, showConnectionPage = false) => {
    if (requestError.name === 'BackendConnectionError') {
      setError('')
      if (showConnectionPage) {
        setConnectionError('')
        setConnectionPageError(requestError.message)
      } else {
        setConnectionError(requestError.message)
      }
    } else {
      setError(requestError.message)
    }
  }, [])

  const fetchRecords = useCallback(async () => {
    const requestResources = currentUser.role === 'TEACHER'
      ? [...visibleResources, resources.find((resource) => resource.key === 'users')]
      : visibleResources
    const entries = await Promise.all(requestResources.map(async (resource) => {
      const data = await request(resource.endpoint)
      return [resource.key, data]
    }))
    if (currentUser.role === 'STUDENT') {
      entries.push(['lessonQuizProgress', await request('/learning/lesson-progress')])
    }
    return Object.fromEntries(entries)
  }, [currentUser.role, visibleResources])

  const loadRecords = useCallback(async (showConnectionPageOnFailure = false) => {
    try {
      setRecords(await fetchRecords())
      setError('')
      setConnectionError('')
      setConnectionPageError('')
    } catch (loadError) {
      reportError(loadError, showConnectionPageOnFailure)
    } finally {
      setLoading(false)
    }
  }, [fetchRecords, reportError])

  useEffect(() => {
    let cancelled = false
    fetchRecords()
      .then((data) => {
        if (!cancelled) {
          setRecords(data)
          setConnectionError('')
        }
      })
      .catch((loadError) => {
        if (!cancelled) reportError(loadError)
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })
    return () => { cancelled = true }
  }, [fetchRecords, reportError])

  const refreshRecords = (showConnectionPageOnFailure = false) => {
    setLoading(true)
    return loadRecords(showConnectionPageOnFailure)
  }

  const activeResource = resources.find((resource) => resource.key === activeKey)
  const rows = records[activeKey] ?? EMPTY_RECORDS
  const visibleRows = useMemo(() => {
    const query = search.trim().toLowerCase()
    if (!query || !activeResource) return rows
    return rows.filter((row) => activeResource.columns.some((column) =>
      displayValue(valueAtPath(row, column.key), column).toLowerCase().includes(query),
    ))
  }, [activeResource, rows, search])

  const openForm = async (row = null) => {
    setError('')
    setNotice('')
    setLessonPdfFile(null)
    setRemoveLessonPdf(false)
    setLessonPdfInputKey((current) => current + 1)
    if (activeKey === 'quizzes') setQuizDifficultyTab('EASY')
    setQuizQuestionDrafts(activeKey === 'quizzes' && !row ? [newQuizQuestionDraft('EASY')] : [])
    const values = Object.fromEntries(activeResource.fields.map((field) => {
      let value = row ? row[field.key] : initialFormValue(field)
      if (field.key === 'teacherId' && row) value = row.teacher?.id
      if (field.key === 'classroomId' && row) value = row.classroom?.id
      if (field.key === 'userId' && row) value = row.user?.id
      if (field.key === 'lessonId' && row) value = row.lesson?.id
      if (field.key === 'quizId' && row) value = row.quiz?.id
      if (field.key === 'studentId' && row) value = row.student?.id
      if (field.key === 'studentIds' && row) value = row.students?.map((student) => student.id) ?? []
      if (field.key === 'options') value = (row?.options ?? []).join('\n')
      if (field.key === 'answers') value = {}
      if (field.key === 'isRead') value = row?.isRead ?? false
      if (field.key === 'password') value = ''
      return [field.key, value ?? initialFormValue(field)]
    }))
    setForm(values)
    if (activeKey === 'quizzes' && row) {
      try {
        const existingQuestions = await request(`/questions?quizId=${encodeURIComponent(row.id)}`)
        const questionDrafts = existingQuestions.length ? existingQuestions.map((question) => ({
          id: question.id,
          text: question.text,
          optionsText: question.options.join('\n'),
          correctAnswer: question.correctAnswer,
          difficulty: question.difficulty ?? 'MEDIUM',
          skillTag: question.skillTag ?? '',
          gradeBand: question.gradeBand ?? '',
        })) : [newQuizQuestionDraft('EASY')]
        setQuizQuestionDrafts(questionDrafts)
        setQuizDifficultyTab(questionDrafts[0].difficulty)
      } catch (loadError) {
        reportError(loadError)
        return
      }
    }
    if (activeKey === 'attempts') {
      try {
        setQuestions(await request('/questions'))
      } catch (loadError) {
        reportError(loadError)
        return
      }
    }
    setModal(row ? { mode: 'edit', row } : { mode: 'create' })
  }

  const closeForm = () => {
    setModal(null)
    setLessonPdfFile(null)
    setRemoveLessonPdf(false)
    setLessonPdfInputKey((current) => current + 1)
  }

  const saveRecord = async (event) => {
    event.preventDefault()
    setError('')
    if (activeKey === 'quizzes' && (form.adaptiveRuleId === '' || form.adaptiveRuleId == null)) {
      setError('Choose an adaptive rule before saving the quiz.')
      return
    }
    if (activeKey === 'adaptiveRules' && Number(form.lowerThreshold) >= Number(form.upperThreshold)) {
      setError('The lower cutoff must be less than the harder cutoff.')
      return
    }
    if (activeKey === 'lessons' && lessonPdfFile) {
      if (!lessonPdfFile.name.toLowerCase().endsWith('.pdf')) {
        setError('Choose a PDF file for the lesson.')
        return
      }
      if (lessonPdfFile.size > 3 * 1024 * 1024) {
        setError('Lesson PDFs must be 3 MB or smaller.')
        return
      }
    }
    let quizQuestions
    if (activeKey === 'quizzes') {
      quizQuestions = quizQuestionDrafts.map((question) => {
        const values = {
          text: question.text.trim(),
          options: questionOptions(question.optionsText),
          correctAnswer: question.correctAnswer,
          difficulty: question.difficulty,
          skillTag: question.skillTag.trim(),
          gradeBand: question.gradeBand.trim(),
        }
        return question.id == null ? values : { id: question.id, ...values }
      })
      const invalidIndex = quizQuestions.findIndex((question) =>
        !question.text ||
        question.options.length < 2 ||
        new Set(question.options).size !== question.options.length ||
        !question.options.includes(question.correctAnswer),
      )
      if (invalidIndex !== -1) {
        setError(`Question ${invalidIndex + 1} needs a question, at least two unique choices, and a correct choice selected from those choices.`)
        return
      }
      const missingDifficulties = Object.entries(quizDifficultyLabels)
        .filter(([difficulty]) => !quizQuestions.some((question) => question.difficulty === difficulty))
        .map(([, label]) => label)
      if (missingDifficulties.length > 0) {
        setError(`Add at least one question to each difficulty level. Missing: ${missingDifficulties.join(', ')}.`)
        return
      }
    }
    setSaving(true)
    try {
      const payload = { ...form }
      if (quizQuestions) payload.questions = quizQuestions
      if (Array.isArray(payload.options)) payload.options = payload.options.join('\n')
      if (typeof payload.options === 'string') {
        payload.options = payload.options.split('\n').map((option) => option.trim()).filter(Boolean)
      }
      for (const field of activeResource.fields) {
        if (field.type === 'relation' && payload[field.key] !== '') {
          payload[field.key] = Number(payload[field.key])
        }
        if (field.type === 'multiRelation') payload[field.key] = (payload[field.key] ?? []).map(Number)
        if (field.type === 'number') payload[field.key] = Number(payload[field.key])
      }
      if (activeKey === 'users' && !payload.password) delete payload.password
      const url = activeKey === 'quizzes'
        ? modal.mode === 'edit'
          ? `${activeResource.endpoint}/${modal.row.id}/content`
          : `${activeResource.endpoint}/with-questions`
        : modal.mode === 'edit'
          ? `${activeResource.endpoint}/${modal.row.id}`
          : activeResource.createEndpoint ?? activeResource.endpoint
      let requestBody = JSON.stringify(payload)
      if (activeKey === 'lessons') {
        const lessonFormData = new FormData()
        lessonFormData.append('lesson', new Blob([JSON.stringify(payload)], { type: 'application/json' }))
        if (lessonPdfFile) lessonFormData.append('document', lessonPdfFile)
        if (removeLessonPdf) lessonFormData.append('removeDocument', 'true')
        requestBody = lessonFormData
      }
      await request(url, {
        method: modal.mode === 'edit' ? 'PUT' : 'POST',
        body: requestBody,
      })
      setModal(null)
      setLessonPdfFile(null)
      setRemoveLessonPdf(false)
      setLessonPdfInputKey((current) => current + 1)
      setNotice(`${activeResource.singular} ${modal.mode === 'edit' ? 'updated' : 'created'}.`)
      await refreshRecords()
    } catch (saveError) {
      reportError(saveError)
    } finally {
      setSaving(false)
    }
  }

  const deleteRecord = async (row) => {
    const deleteMessage = activeKey === 'adaptiveRules'
      ? `Delete "${activeResource.title(row)}"? Quizzes using this rule will switch to the default rule.`
      : `Delete "${activeResource.title(row)}"? This action cannot be undone.`
    if (!window.confirm(deleteMessage)) return
    setError('')
    setNotice('')
    try {
      await request(`${activeResource.endpoint}/${row.id}`, { method: 'DELETE' })
      setNotice(`${activeResource.singular} deleted.`)
      await refreshRecords()
    } catch (deleteError) {
      reportError(deleteError)
    }
  }

  const toggleQuizPublication = async (quiz) => {
    setError('')
    setNotice('')
    try {
      const action = quiz.published ? 'unpublish' : 'publish'
      await request(`/quizzes/${quiz.id}/${action}`, { method: 'POST' })
      setNotice(`Quiz ${quiz.published ? 'unpublished' : 'published'}.`)
      await refreshRecords()
    } catch (actionError) {
      reportError(actionError)
    }
  }

  const hasStudentAttempt = (quizId) =>
    (records.attempts ?? []).some((attempt) =>
      attempt.quiz?.id === quizId && attempt.learnerSubmission === true,
    )

  const canEditRow = (resource, row) => {
    if (resource.key === 'adaptiveRules') {
      return !row.defaultRule
    }
    if (resource.key === 'quizzes') {
      return !row.topicKey && !row.published && !hasStudentAttempt(row.id)
    }
    if (resource.key === 'questions') {
      return row.quiz && !row.quiz.topicKey && !row.quiz.published && !hasStudentAttempt(row.quiz.id)
    }
    return true
  }

  const canDeleteRow = (resource, row) => {
    if (resource.key === 'adaptiveRules') {
      return !row.defaultRule
    }
    if (resource.key === 'quizzes') {
      return !row.topicKey && !hasStudentAttempt(row.id)
    }
    if (resource.key === 'questions') {
      const sameLevelQuestions = (records.questions ?? []).filter((question) =>
        question.quiz?.id === row.quiz?.id && question.difficulty === row.difficulty,
      )
      return row.quiz &&
        !row.quiz.topicKey &&
        !row.quiz.published &&
        !hasStudentAttempt(row.quiz.id) &&
        sameLevelQuestions.length > 1
    }
    return true
  }

  const missingQuizDifficulties = Object.entries(quizDifficultyLabels)
    .filter(([difficulty]) => !quizQuestionDrafts.some((question) => question.difficulty === difficulty))
    .map(([, label]) => label)
  const quizDifficultyCounts = Object.fromEntries(Object.keys(quizDifficultyLabels).map((difficulty) => [
    difficulty,
    quizQuestionDrafts.filter((question) => question.difficulty === difficulty).length,
  ]))
  const activeQuizQuestionDrafts = quizQuestionDrafts
    .map((question, index) => ({ question, index }))
    .filter(({ question }) => question.difficulty === quizDifficultyTab)
  const handleQuizDifficultyKeyDown = (event, difficulty) => {
    const difficulties = Object.keys(quizDifficultyLabels)
    const currentIndex = difficulties.indexOf(difficulty)
    let nextIndex
    switch (event.key) {
      case 'ArrowRight':
        nextIndex = (currentIndex + 1) % difficulties.length
        break
      case 'ArrowLeft':
        nextIndex = (currentIndex - 1 + difficulties.length) % difficulties.length
        break
      case 'Home':
        nextIndex = 0
        break
      case 'End':
        nextIndex = difficulties.length - 1
        break
      default:
        return
    }
    event.preventDefault()
    const nextDifficulty = difficulties[nextIndex]
    setQuizDifficultyTab(nextDifficulty)
    document.getElementById(`quiz-difficulty-tab-${nextDifficulty.toLowerCase()}`)?.focus()
  }

  const changeFormValue = (key, value) => {
    setForm((current) => ({ ...current, [key]: value }))
  }

  const filteredQuestions = questions.filter((question) =>
    (!form.quizId || question.quiz?.id === Number(form.quizId)) &&
    (!form.difficulty || question.difficulty === form.difficulty),
  )

  if (connectionPageError) {
    return (
      <main className="connection-error-page">
        <section className="connection-error-content" role="alert">
          <p className="eyebrow">CONNECTION ERROR</p>
          <h1>Backend unavailable</h1>
          <p>{connectionPageError}</p>
          <button
            className="button button-primary"
            onClick={() => refreshRecords(true)}
            disabled={loading}
          >
            {loading ? 'Retrying...' : 'Retry connection'}
          </button>
        </section>
      </main>
    )
  }

  return (
    <div className="app-shell">
      <Sidebar
        activeKey={activeKey}
        resources={visibleResources}
        records={records}
        loading={loading}
        showPractice={currentUser.role === 'STUDENT'}
        showTeacherPerformance={currentUser.role === 'TEACHER'}
        onLessonQuizzesClick={() => {
          setActiveKey('lesson-quizzes')
          setSearch('')
          setError('')
          setNotice('')
        }}
        onOverviewClick={() => {
          setActiveKey('dashboard')
          setSearch('')
        }}
        onPracticeClick={() => {
          setActiveKey('practice')
          setSearch('')
          setError('')
          setNotice('')
        }}
        onTeacherPerformanceClick={() => {
          setActiveKey('teacher-performance')
          setSearch('')
          setError('')
          setNotice('')
        }}
        onResourceClick={(key) => {
          setActiveKey(key)
          setSearch('')
          setError('')
          setNotice('')
        }}
      />

      <main className="main-panel">
        <header className="topbar">
          <div className="breadcrumb">Workspace <span>/</span> {activeResource?.label ?? (activeKey === 'teacher-performance' ? 'Class performance' : activeKey === 'lesson-quizzes' ? 'Lesson quizzes' : activeKey === 'practice' ? 'Practice math' : currentUser.role === 'STUDENT' ? 'My progress' : 'Overview')}</div>
          <div className="workspace-account">
            <span className="connection-indicator"><i aria-hidden="true" />Signed in</span>
            <AccountMenu currentUser={currentUser} onAccountChanged={onAccountChanged} onLogout={onLogout} />
            <button
              type="button"
              className="theme-toggle"
              aria-label={`Switch to ${theme === 'dark' ? 'light' : 'dark'} mode`}
              title={`Switch to ${theme === 'dark' ? 'light' : 'dark'} mode`}
              onClick={onToggleTheme}
            >
              {theme === 'dark' ? (
                <svg aria-hidden="true" viewBox="0 0 24 24">
                  <circle cx="12" cy="12" r="4" />
                  <path d="M12 2v2m0 16v2M4.93 4.93l1.42 1.42m11.3 11.3 1.42 1.42M2 12h2m16 0h2M4.93 19.07l1.42-1.42m11.3-11.3 1.42-1.42" />
                </svg>
              ) : (
                <svg aria-hidden="true" viewBox="0 0 24 24">
                  <path d="M20.2 15.1A8.5 8.5 0 0 1 8.9 3.8 8.7 8.7 0 1 0 20.2 15.1Z" />
                </svg>
              )}
            </button>
          </div>
        </header>

        <div className="page-content">
          {logoutError && <div className="alert alert-error" role="alert">{logoutError}</div>}
          {error && (
            <div className="alert alert-error" role="alert">
              <span>{error}</span>
              <button className="text-button" onClick={refreshRecords}>Retry</button>
            </div>
          )}
          {notice && <div className="alert alert-success" role="status">{notice}</div>}

          {activeKey === 'dashboard' || (activeKey === 'progress' && currentUser.role === 'STUDENT') ? (
            currentUser.role === 'STUDENT' ? (
              <StudentProgressDashboard
                user={currentUser}
                records={records}
                loading={loading}
                hasError={Boolean(error || connectionError)}
                onViewLessons={() => setActiveKey('lesson-quizzes')}
                onPractice={() => setActiveKey('practice')}
              />
            ) : (
              <Dashboard resources={visibleResources} records={records} loading={loading} onSelect={(key) => {
                setActiveKey(key)
                setSearch('')
                setError('')
                setNotice('')
              }} showPractice={false} onPractice={() => setActiveKey('practice')} />
            )
          ) : activeKey === 'teacher-performance' && currentUser.role === 'TEACHER' ? (
            <TeacherPerformancePanel />
          ) : activeKey === 'practice' && currentUser.role === 'STUDENT' ? (
            <PracticePanel />
          ) : activeKey === 'lesson-quizzes' && currentUser.role === 'STUDENT' ? (
            <LessonQuizPanel onProgressUpdated={refreshRecords} />
          ) : activeResource ? (
            <ResourcePanel
              resource={activeResource}
              rows={visibleRows}
              loading={loading}
              canManage={currentUser.role === 'TEACHER'}
              search={search}
              onSearchChange={setSearch}
              onAdd={() => openForm()}
              onEdit={(row) => openForm(row)}
              onDelete={deleteRecord}
              onTogglePublish={toggleQuizPublication}
              canEditRow={(row) => canEditRow(activeResource, row)}
              canDeleteRow={(row) => canDeleteRow(activeResource, row)}
              hasStudentAttempt={hasStudentAttempt}
              totalRows={rows.length}
            />
          ) : null}
        </div>
      </main>

      {modal && activeResource && (
        <div className="modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) closeForm() }}>
          <section className={`form-dialog${activeKey === 'quizzes' ? ' form-dialog-quiz' : ''}`} role="dialog" aria-modal="true" aria-labelledby="form-title">
            <header className="dialog-heading">
              <div><p className="eyebrow">{modal.mode === 'edit' ? 'UPDATE RECORD' : 'NEW RECORD'}</p><h2 id="form-title">{modal.mode === 'edit' ? 'Edit' : 'Add'} {activeResource.singular}</h2></div>
              <button className="close-button" onClick={closeForm} aria-label="Close form">X</button>
            </header>
            <form onSubmit={saveRecord}>
              <div className={`form-fields${activeKey === 'quizzes' ? ' quiz-form-fields' : ''}`}>
                {activeResource.fields.map((field) => (
                  <FormField
                    key={field.key}
                    field={{
                      ...field,
                      optionsValue: field.key === 'correctAnswer' ? form.options : field.optionsValue,
                      requiredOnCreate: field.requiredOnCreate && modal.mode === 'create',
                    }}
                    value={form[field.key]}
                    options={field.type === 'relation' || field.type === 'multiRelation' ? (records[field.source] ?? []).filter((item) => !field.filter || field.filter(item)) : []}
                    questions={filteredQuestions}
                    onChange={(value) => changeFormValue(field.key, value)}
                    onAnswerChange={(questionId, answer) => setForm((current) => ({ ...current, answers: { ...current.answers, [questionId]: answer } }))}
                  />
                ))}
                {activeKey === 'lessons' && (
                  <section className="lesson-document-upload" aria-labelledby="lesson-pdf-label">
                    <div className="form-field">
                      <label id="lesson-pdf-label" htmlFor="lesson-pdf">Lesson PDF (optional)</label>
                      <small id="lesson-pdf-help">Upload a PDF up to 3 MB. Students can preview and download it.</small>
                      <input
                        key={lessonPdfInputKey}
                        id="lesson-pdf"
                        type="file"
                        accept=".pdf,application/pdf"
                        aria-describedby="lesson-pdf-help"
                        onChange={(event) => {
                          setLessonPdfFile(event.target.files?.[0] ?? null)
                          if (event.target.files?.[0]) setRemoveLessonPdf(false)
                        }}
                      />
                    </div>
                    {lessonPdfFile && (
                      <div className="lesson-document-selected">
                        <span>
                          Selected: {lessonPdfFile.name}
                          {modal.mode === 'edit' && modal.row.documentFileName && ' (will replace the current PDF)'}
                        </span>
                        <button
                          type="button"
                          className="text-button"
                          onClick={() => {
                            setLessonPdfFile(null)
                            setLessonPdfInputKey((current) => current + 1)
                          }}
                        >
                          Clear selection
                        </button>
                      </div>
                    )}
                    {modal.mode === 'edit' && modal.row.documentFileName && !lessonPdfFile && !removeLessonPdf && (
                      <div className="lesson-document-current">
                        <span>Current PDF: {modal.row.documentFileName}</span>
                        <button
                          type="button"
                          className="text-button"
                          onClick={() => setRemoveLessonPdf(true)}
                        >
                          Remove current PDF
                        </button>
                      </div>
                    )}
                    {removeLessonPdf && (
                      <div className="lesson-document-selected">
                        <span>The current PDF will be removed when you save.</span>
                        <button type="button" className="text-button" onClick={() => setRemoveLessonPdf(false)}>Undo</button>
                      </div>
                    )}
                  </section>
                )}
                {activeKey === 'quizzes' && (
                  <section className="quiz-question-builder" aria-labelledby="quiz-question-builder-title">
                    <div className="quiz-question-builder-heading">
                      <div>
                        <h3 id="quiz-question-builder-title">Questions</h3>
                        <p>Choose a difficulty tab, then add as many questions as you need at that level.</p>
                      </div>
                      <button
                        type="button"
                        className="button button-quiet"
                        onClick={() => setQuizQuestionDrafts((current) => [...current, newQuizQuestionDraft(quizDifficultyTab)])}
                      >
                        Add question
                      </button>
                    </div>
                    <div className="quiz-difficulty-tabs" role="tablist" aria-label="Question difficulty">
                      {Object.entries(quizDifficultyLabels).map(([difficulty, label]) => (
                        <button
                          key={difficulty}
                          id={`quiz-difficulty-tab-${difficulty.toLowerCase()}`}
                          type="button"
                          className={`quiz-difficulty-tab${quizDifficultyTab === difficulty ? ' is-active' : ''}`}
                          role="tab"
                          aria-selected={quizDifficultyTab === difficulty}
                          tabIndex={quizDifficultyTab === difficulty ? 0 : -1}
                          aria-controls={`quiz-difficulty-panel-${difficulty.toLowerCase()}`}
                          onKeyDown={(event) => handleQuizDifficultyKeyDown(event, difficulty)}
                          onClick={() => setQuizDifficultyTab(difficulty)}
                        >
                          <span>{label}</span>
                          <span className="quiz-difficulty-count">{quizDifficultyCounts[difficulty]}</span>
                        </button>
                      ))}
                    </div>
                    <div
                      className="quiz-difficulty-panel"
                      id={`quiz-difficulty-panel-${quizDifficultyTab.toLowerCase()}`}
                      role="tabpanel"
                      aria-labelledby={`quiz-difficulty-tab-${quizDifficultyTab.toLowerCase()}`}
                      tabIndex={0}
                    >
                      {activeQuizQuestionDrafts.length === 0 ? (
                        <div className="quiz-empty-level">
                          No {quizDifficultyLabels[quizDifficultyTab]} questions yet. Add one to start this level.
                        </div>
                      ) : (
                        <div className="quiz-question-grid">
                          {activeQuizQuestionDrafts.map(({ question, index }) => {
                            const options = questionOptions(question.optionsText)
                            const updateQuestion = (key, value) => {
                              setQuizQuestionDrafts((current) => current.map((item, itemIndex) => {
                                if (itemIndex !== index) return item
                                const updated = { ...item, [key]: value }
                                if (key === 'optionsText' && !questionOptions(value).includes(item.correctAnswer)) {
                                  updated.correctAnswer = ''
                                }
                                return updated
                              }))
                            }
                            return (
                              <fieldset className="quiz-question-draft" key={index}>
                                <legend>Question {index + 1}</legend>
                                {quizQuestionDrafts.length > 1 && (
                                  <button
                                    type="button"
                                    className="text-button quiz-question-remove"
                                    onClick={() => setQuizQuestionDrafts((current) => current.filter((_, itemIndex) => itemIndex !== index))}
                                  >
                                    Remove
                                  </button>
                                )}
                                <div className="quiz-question-fields">
                                  <div className="form-field quiz-field-wide">
                                    <label htmlFor={`quiz-question-${index}`}>Question <span className="required-mark">*</span></label>
                                    <textarea
                                      id={`quiz-question-${index}`}
                                      value={question.text}
                                      rows={2}
                                      required
                                      onChange={(event) => updateQuestion('text', event.target.value)}
                                    />
                                  </div>
                                  <div className="form-field quiz-field-wide">
                                    <label htmlFor={`quiz-options-${index}`}>Answer choices <span className="required-mark">*</span></label>
                                    <small>Enter one choice per line; add at least two.</small>
                                    <textarea
                                      id={`quiz-options-${index}`}
                                      value={question.optionsText}
                                      rows={4}
                                      required
                                      placeholder={'Choice one\nChoice two\nChoice three'}
                                      onChange={(event) => updateQuestion('optionsText', event.target.value)}
                                    />
                                  </div>
                                  <div className="form-field">
                                    <label htmlFor={`quiz-correct-answer-${index}`}>Correct choice <span className="required-mark">*</span></label>
                                    <select
                                      id={`quiz-correct-answer-${index}`}
                                      value={question.correctAnswer}
                                      required
                                      onChange={(event) => updateQuestion('correctAnswer', event.target.value)}
                                    >
                                      <option value="">Select the correct choice</option>
                                      {options.map((option, optionIndex) => <option key={`${option}-${optionIndex}`} value={option}>{option}</option>)}
                                    </select>
                                  </div>
                                  <div className="form-field">
                                    <label htmlFor={`quiz-skill-tag-${index}`}>Skill tag</label>
                                    <input
                                      id={`quiz-skill-tag-${index}`}
                                      value={question.skillTag}
                                      onChange={(event) => updateQuestion('skillTag', event.target.value)}
                                    />
                                  </div>
                                  <div className="form-field">
                                    <label htmlFor={`quiz-grade-band-${index}`}>Grade band</label>
                                    <input
                                      id={`quiz-grade-band-${index}`}
                                      value={question.gradeBand}
                                      placeholder="For example, Grades 6-8"
                                      onChange={(event) => updateQuestion('gradeBand', event.target.value)}
                                    />
                                  </div>
                                </div>
                              </fieldset>
                            )
                          })}
                        </div>
                      )}
                    </div>
                  </section>
                )}
              </div>
              {activeKey === 'quizzes' && missingQuizDifficulties.length > 0 && (
                <div className="quiz-difficulty-warning" role="status">
                  Add at least one question for each difficulty before creating this quiz.
                  Missing: {missingQuizDifficulties.join(', ')}.
                </div>
              )}
              <div className="dialog-actions">
                <button type="button" className="button button-quiet" onClick={closeForm} disabled={saving}>Cancel</button>
                <button type="submit" className="button button-primary" disabled={saving}>{saving ? 'Saving...' : modal.mode === 'edit' ? 'Save changes' : 'Create record'}</button>
              </div>
            </form>
          </section>
        </div>
      )}

      {connectionError && (
        <div className="modal-backdrop" role="presentation">
          <section className="form-dialog connection-dialog" role="alertdialog" aria-modal="true" aria-labelledby="connection-error-title" aria-describedby="connection-error-message">
            <header className="dialog-heading">
              <div><p className="eyebrow">CONNECTION ERROR</p><h2 id="connection-error-title">Backend unavailable</h2></div>
              <button className="close-button" onClick={() => setConnectionError('')} aria-label="Close error dialog">X</button>
            </header>
            <div className="connection-dialog-content">
              <p id="connection-error-message">{connectionError}</p>
              <div className="dialog-actions">
                <button type="button" className="button button-quiet" onClick={() => setConnectionError('')}>Close</button>
                <button type="button" className="button button-primary" onClick={() => refreshRecords(true)} disabled={loading}>{loading ? 'Retrying...' : 'Retry'}</button>
              </div>
            </div>
          </section>
        </div>
      )}
    </div>
  )
}

function Sidebar({ activeKey, resources, records, loading, showPractice, showTeacherPerformance, onOverviewClick, onPracticeClick, onLessonQuizzesClick, onTeacherPerformanceClick, onResourceClick }) {
  return (
    <aside className="sidebar" aria-label="Main navigation">
      <button className="brand" onClick={onOverviewClick}>
        <span className="brand-mark" aria-hidden="true"><img src="/adaptilearn-logo.svg" alt="" /></span>
        <span>AdaptiLearn</span>
      </button>
      <div className="nav-label">WORKSPACE</div>
      <button className={`nav-item ${activeKey === 'dashboard' ? 'active' : ''}`} onClick={onOverviewClick}>
        <span className="nav-icon" aria-hidden="true">D</span> {showPractice ? 'My progress' : 'Overview'}
      </button>
      {showTeacherPerformance && (
        <button className={`nav-item ${activeKey === 'teacher-performance' ? 'active' : ''}`} onClick={onTeacherPerformanceClick}>
          <span className="nav-icon" aria-hidden="true">P</span> Class performance
        </button>
      )}
      {showPractice && (
        <button className={`nav-item ${activeKey === 'practice' ? 'active' : ''}`} onClick={onPracticeClick}>
          <span className="nav-icon" aria-hidden="true">M</span> Practice math
        </button>
      )}
      {showPractice && (
        <button className={`nav-item ${activeKey === 'lesson-quizzes' ? 'active' : ''}`} onClick={onLessonQuizzesClick}>
          <span className="nav-icon" aria-hidden="true">L</span> Lesson quizzes
        </button>
      )}
      <div className="nav-label nav-label-spaced">LEARNING DATA</div>
      {resources.map((resource, index) => {
        const resourceCount = resource.key === 'progress' && showPractice
          ? records.lessonQuizProgress?.length ?? 0
          : records[resource.key]?.length ?? 0
        return (
          <button
            className={`nav-item ${activeKey === resource.key ? 'active' : ''}`}
            key={resource.key}
            onClick={() => onResourceClick(resource.key)}
          >
            <span className="nav-icon" aria-hidden="true">{String(index + 1).padStart(2, '0')}</span>
            {resource.label}
            <span className="nav-count">
              {loading ? <span className="skeleton skeleton-sidebar-count" aria-hidden="true" /> : resourceCount}
            </span>
          </button>
        )
      })}
      <div className="sidebar-footer">
        <img className="avatar" src="/zenzone-logo.png" alt="" />
        <span><strong>ZenZone</strong><small>Learning workspace</small></span>
      </div>
    </aside>
  )
}

function StudentProgressDashboard({ user, records, loading, hasError, onViewLessons, onPractice }) {
  const lessonProgress = records.lessonQuizProgress ?? EMPTY_RECORDS
  const lessonPercentages = lessonProgress.map((record) => Number(record.progressPercent))
  const averageProgress = lessonPercentages.length
    ? lessonPercentages.reduce((sum, progressPercent) => sum + progressPercent, 0) / lessonPercentages.length
    : null
  const completedLessons = lessonProgress.filter((record) => record.progressPercent >= 100).length

  return (
    <>
      <section className="welcome-panel student-progress-hero">
        <div>
          <p className="eyebrow">YOUR LEARNING PROGRESS</p>
          <h1>Keep building your skills, {user.firstName}.</h1>
          <p>See your highest completed quiz level for each lesson. Practice attempts never reduce your progress.</p>
          <div className="student-progress-actions">
            <button className="button button-primary" onClick={onViewLessons}>View lessons</button>
            <button className="button button-quiet" onClick={onPractice}>Practice math</button>
          </div>
        </div>
      </section>

      <section className="overview-stats student-progress-stats" aria-label="Progress summary" aria-busy={loading}>
        <article className="stat-card">
          <span className="stat-icon">01</span>
          <p>Lessons tracked</p>
          <strong>{loading ? <span className="skeleton skeleton-stat-number" aria-hidden="true" /> : lessonProgress.length}</strong>
          <small>Lessons with published quizzes</small>
        </article>
        <article className="stat-card">
          <span className="stat-icon">02</span>
          <p>Lessons completed</p>
          <strong>{loading ? <span className="skeleton skeleton-stat-number" aria-hidden="true" /> : completedLessons}</strong>
          <small>Marked complete</small>
        </article>
        <article className="stat-card">
          <span className="stat-icon">03</span>
          <p>Average lesson progress</p>
          <strong>{loading ? <span className="skeleton skeleton-stat-number" aria-hidden="true" /> : averageProgress === null ? '—' : `${Math.round(averageProgress)}%`}</strong>
          <small>Across lessons with published quizzes</small>
        </article>
      </section>

      <section className="section-heading">
        <div><p className="eyebrow">YOUR LESSONS</p><h2>Progress by lesson</h2></div>
      </section>
      <section className="panel student-progress-list" aria-label="Progress by lesson" aria-busy={loading}>
        {loading ? (
          <div className="student-progress-loading">
            <span className="visually-hidden" role="status">Loading your progress</span>
            {Array.from({ length: 3 }, (_, index) => (
              <div className="student-progress-loading-row" key={index} aria-hidden="true">
                <span className="skeleton student-progress-loading-lesson" />
                <span className="skeleton student-progress-loading-meter" />
              </div>
            ))}
          </div>
        ) : hasError ? (
          <p className="student-progress-empty">Your progress could not be loaded. Use Retry above to try again.</p>
        ) : lessonProgress.length === 0 ? (
          <div className="student-progress-empty">
            <strong>No published lesson quizzes yet</strong>
            <p>Your progress will appear here when a teacher publishes a lesson quiz.</p>
            <button className="button button-primary" onClick={onViewLessons}>Browse lessons</button>
          </div>
        ) : (
          <>
            <div className="student-progress-table-head" aria-hidden="true">
              <span>Lesson</span><span>Quiz-level progress</span>
            </div>
            <ul className="student-progress-rows">
              {lessonProgress.map((record) => {
                const progressPercent = Math.min(100, Math.max(0, Number(record.progressPercent) || 0))
                return (
                  <li className="student-progress-row" key={record.lessonId}>
                    <strong className="student-progress-lesson">{record.lessonTitle}</strong>
                    <div className="student-progress-meter">
                      <div className="student-progress-meter-label">
                        <strong>{Math.round(progressPercent)}%</strong>
                        <small>{record.completedLevels} of {record.totalLevels} quiz levels completed</small>
                      </div>
                      <div
                        className="student-progress-meter-track"
                        role="progressbar"
                        aria-label={`${record.lessonTitle} progress`}
                        aria-valuemin="0"
                        aria-valuemax="100"
                        aria-valuenow={progressPercent}
                      >
                        <span style={{ width: `${progressPercent}%` }} />
                      </div>
                    </div>
                  </li>
                )
              })}
            </ul>
          </>
        )}
      </section>
    </>
  )
}

function Dashboard({ resources, records, loading, onSelect, showPractice, onPractice }) {
  const total = resources.reduce((sum, resource) => sum + (records[resource.key]?.length ?? 0), 0)
  const contentCount = ['lessons', 'quizzes', 'questions']
    .reduce((sum, key) => sum + (records[key]?.length ?? 0), 0)
  return (
    <>
      <section className="welcome-panel">
        <div>
          <p className="eyebrow">YOUR LEARNING WORKSPACE</p>
          <h1>Good learning starts here.</h1>
          <p>Keep lessons, quizzes, and learner progress organized in one simple space.</p>
          {showPractice && <button className="button button-primary" onClick={onPractice}>Practice math</button>}
        </div>
        <div className="welcome-art" aria-hidden="true"><span>Learn</span><i /><b /></div>
      </section>
      <section className="overview-stats" aria-label="Workspace summary" aria-busy={loading}>
        <article className="stat-card"><span className="stat-icon">01</span><p>Total records</p><strong>{loading ? <span className="skeleton skeleton-stat-number" aria-hidden="true" /> : total}</strong><small>Across your workspace</small></article>
        <article className="stat-card"><span className="stat-icon">02</span><p>Learning content</p><strong>{loading ? <span className="skeleton skeleton-stat-number" aria-hidden="true" /> : contentCount}</strong><small>Lessons, quizzes, questions</small></article>
        <article className="stat-card"><span className="stat-icon">03</span><p>People</p><strong>{loading ? <span className="skeleton skeleton-stat-number" aria-hidden="true" /> : records.users?.length ?? 0}</strong><small>Students and teachers</small></article>
      </section>
      <section className="section-heading"><div><p className="eyebrow">QUICK ACCESS</p><h2>Manage your learning data</h2></div></section>
      <section className="resource-grid" aria-label="Learning data sections" aria-busy={loading}>
        {resources.map((resource, index) => (
          <button className="resource-card" key={resource.key} onClick={() => onSelect(resource.key)}>
            <span className={`resource-icon resource-icon-${index % 4}`}>{String(index + 1).padStart(2, '0')}</span>
            <span className="resource-card-copy"><strong>{resource.label}</strong><small>{resource.description}</small></span>
            <span className="resource-arrow" aria-hidden="true">&gt;</span>
            <span className="resource-total">{loading ? <span className="skeleton skeleton-resource-count" aria-hidden="true" /> : `${records[resource.key]?.length ?? 0} records`}</span>
          </button>
        ))}
      </section>
    </>
  )
}

function ResourcePanel({
  resource,
  rows,
  loading,
  canManage,
  search,
  onSearchChange,
  onAdd,
  onEdit,
  onDelete,
  onTogglePublish,
  canEditRow,
  canDeleteRow,
  hasStudentAttempt,
  totalRows,
}) {
  return (
    <>
      <section className="page-heading">
        <div>
          <p className="eyebrow">DATA MANAGEMENT</p>
          <h1>{resource.label}</h1>
          <p className="page-description">{resource.description}</p>
        </div>
        {canManage && (
          <button className="button button-primary" onClick={onAdd}>
            <span aria-hidden="true">+</span> Add {resource.singular}
          </button>
        )}
      </section>

      <section className="panel data-panel" aria-label={`${resource.label} list`} aria-busy={loading}>
        <div className="panel-toolbar">
          <div><h2>All {resource.label.toLowerCase()}</h2><p>{totalRows} record{totalRows === 1 ? '' : 's'}</p></div>
          <label className="search-box">
            <span aria-hidden="true">S</span>
            <span className="visually-hidden">Search {resource.label.toLowerCase()}</span>
            <input type="search" value={search} onChange={(event) => onSearchChange(event.target.value)} placeholder={`Search ${resource.label.toLowerCase()}...`} />
          </label>
        </div>

        {loading ? (
          <div className="table-scroll loading-table">
            <span className="visually-hidden" role="status">Loading {resource.label.toLowerCase()}</span>
            <table aria-hidden="true">
              <thead>
                <tr>
                  {resource.columns.map((column) => <th key={column.key}>{column.label}</th>)}
                  {canManage && <th className="actions-heading">Actions</th>}
                </tr>
              </thead>
              <tbody>
                {Array.from({ length: 5 }, (_, rowIndex) => (
                  <tr key={rowIndex}>
                    {resource.columns.map((column, columnIndex) => (
                      <td key={column.key}>
                        <span className={`skeleton skeleton-cell${columnIndex === 0 ? ' skeleton-cell-primary' : ''}`} />
                      </td>
                    ))}
                    {canManage && <td className="row-actions"><span className="skeleton skeleton-cell skeleton-cell-actions" /></td>}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : rows.length === 0 ? (
          <div className="empty-state">
            <span className="empty-icon" aria-hidden="true">{search ? 'S' : '+'}</span>
            <h3>{search ? 'No matching records' : `No ${resource.label.toLowerCase()} yet`}</h3>
            <p>{search ? 'Try another search term.' : `Add your first ${resource.singular.toLowerCase()} to get started.`}</p>
            {!search && canManage && <button className="button button-secondary" onClick={onAdd}>Add {resource.singular}</button>}
          </div>
        ) : (
          <div className="table-scroll">
            <table>
              <thead>
                <tr>
                  {resource.columns.map((column) => <th key={column.key}>{column.label}</th>)}
                  {canManage && <th className="actions-heading">Actions</th>}
                </tr>
              </thead>
              <tbody>
                {rows.map((row) => (
                  <tr key={row.id}>
                    {resource.columns.map((column, index) => (
                      <td key={column.key}>
                        {index === 0 ? <strong>{displayValue(valueAtPath(row, column.key), column)}</strong> : displayValue(valueAtPath(row, column.key), column)}
                      </td>
                    ))}
                    {canManage && (
                      <td className="row-actions">
                        {resource.key === 'quizzes' &&
                          !row.topicKey &&
                          !(row.published && hasStudentAttempt(row.id)) && (
                          <button
                            className="text-button"
                            onClick={() => onTogglePublish(row)}
                            aria-label={`${row.published ? 'Unpublish' : 'Publish'} ${resource.title(row)}`}
                          >
                            {row.published ? 'Unpublish' : 'Publish'}
                          </button>
                        )}
                        {canEditRow(row) && (
                          <button className="text-button" onClick={() => onEdit(row)} aria-label={`Edit ${resource.title(row)}`}>Edit</button>
                        )}
                        {canDeleteRow(row) && (
                          <button className="text-button danger-text" onClick={() => onDelete(row)} aria-label={`Delete ${resource.title(row)}`}>Delete</button>
                        )}
                        {resource.key === 'quizzes' && Boolean(row.topicKey) && <span className="row-action-note">Premade</span>}
                        {resource.key === 'adaptiveRules' && row.defaultRule && <span className="row-action-note">Built-in (read-only)</span>}
                        {resource.key === 'quizzes' && !row.topicKey && hasStudentAttempt(row.id) && <span className="row-action-note">Locked after attempt</span>}
                        {resource.key === 'questions' && !canEditRow(row) && (
                          <span className="row-action-note">
                            {row.quiz?.topicKey
                              ? 'Premade'
                              : hasStudentAttempt(row.quiz?.id)
                                ? 'Locked after attempt'
                                : 'Unpublish quiz to edit'}
                          </span>
                        )}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </>
  )
}

function FormField({ field, value, options, questions, onChange, onAnswerChange }) {
  const required = field.required || field.requiredOnCreate
  const fieldId = `field-${field.key}`
  let control

  if (field.type === 'relation' || field.type === 'select' || field.type === 'multiRelation') {
    const items = field.type === 'select'
      ? field.options.map((option) => ({ value: option, label: option }))
      : options.map((item) => ({ value: item.id, label: item.fullName ?? item.title ?? item.name }))

    control = (
      <select
        id={fieldId}
        value={field.type === 'multiRelation' ? value ?? [] : value ?? ''}
        multiple={field.type === 'multiRelation'}
        required={required}
        onChange={(event) => onChange(field.type === 'multiRelation' ? Array.from(event.target.selectedOptions, (option) => option.value) : event.target.value)}
      >
        {field.type !== 'multiRelation' && (
          <option value="" disabled={field.placeholderDisabled}>
            {field.placeholder ?? `Select ${field.label.toLowerCase()}`}
          </option>
        )}
        {items.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}
      </select>
    )
  } else if (field.type === 'checkbox') {
    control = <input id={fieldId} type="checkbox" checked={Boolean(value)} onChange={(event) => onChange(event.target.checked)} />
  } else if (field.type === 'options') {
    control = <textarea id={fieldId} value={value ?? ''} rows={4} required onChange={(event) => onChange(event.target.value)} placeholder={'Option one\nOption two'} />
  } else if (field.type === 'answer-option') {
    const answers = typeof value === 'string' ? value : ''
    control = (
      <select id={fieldId} value={answers} required onChange={(event) => onChange(event.target.value)}>
        <option value="">Choose the correct answer</option>
        {(typeof field.optionsValue === 'string' ? field.optionsValue.split('\n') : []).map((option) => <option key={option} value={option}>{option}</option>)}
      </select>
    )
  } else if (field.type === 'answers') {
    control = questions.length ? (
      <div className="answer-list">
        {questions.map((question) => (
          <label className="answer-item" key={question.id}>
            <span>{question.text}</span>
            <select value={value?.[question.id] ?? ''} onChange={(event) => onAnswerChange(question.id, event.target.value)}>
              <option value="">No answer</option>
              {question.options.map((option) => <option key={option} value={option}>{option}</option>)}
            </select>
          </label>
        ))}
      </div>
    ) : <p className="field-note">There are no questions for this quiz and difficulty yet.</p>
  } else if (field.type === 'textarea') {
    control = <textarea id={fieldId} value={value ?? ''} rows={field.rows ?? 3} required={required} onChange={(event) => onChange(event.target.value)} />
  } else {
    control = <input id={fieldId} type={field.type ?? 'text'} value={value ?? ''} min={field.min} max={field.max} step={field.step} required={required} onChange={(event) => onChange(event.target.value)} />
  }

  return (
    <div className={`form-field ${field.type === 'checkbox' ? 'checkbox-field' : ''}`}>
      {field.type !== 'checkbox' && <label htmlFor={fieldId}>{field.label}{required && <span className="required-mark"> *</span>}</label>}
      {field.type === 'checkbox' && <label htmlFor={fieldId}>{field.label}</label>}
      {field.help && <small>{field.help}</small>}
      {control}
    </div>
  )
}

export default AppShell
