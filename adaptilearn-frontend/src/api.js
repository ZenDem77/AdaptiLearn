const API_BASE = import.meta.env.VITE_API_BASE_URL ?? '/api'

let csrfToken = null

async function fetchApi(url, options) {
  try {
    return await fetch(url, options)
  } catch (error) {
    if (error.name === 'AbortError') throw error

    const connectionError = new Error('Could not connect to the AdaptiLearn backend. Check that Spring Boot is running.')
    connectionError.name = 'BackendConnectionError'
    throw connectionError
  }
}

async function readPayload(response) {
  const contentType = response.headers.get('content-type') ?? ''
  return contentType.includes('json') ? response.json() : response.text()
}

function responseError(response, payload, path) {
  let message = typeof payload === 'string'
    ? payload
    : payload.detail ?? payload.message ?? payload.error ?? `Request failed (${response.status})`
  if (response.status === 404 && (path === '/auth/me' || path === '/auth/csrf')) {
    message = 'The authentication API is not available. Restart AdaptiLearn from the project root with .\\mvnw.cmd spring-boot:run.'
  } else if (response.status === 401 && path === '/users/login') {
    message = 'Email or password is incorrect. Check your details and try again.'
  } else if (response.status === 409 && path === '/users/register') {
    message = 'An account with this email already exists. Log in or use another email address.'
  }
  const error = new Error(message)
  error.status = response.status
  error.fieldErrors = typeof payload === 'object' && payload !== null
    ? payload.fieldErrors ?? {}
    : {}
  return error
}

export async function request(path, options = {}) {
  const method = (options.method ?? 'GET').toUpperCase()
  const { responseType, ...fetchOptions } = options
  const isFormData = typeof FormData !== 'undefined' && options.body instanceof FormData
  const headers = {
    ...(options.body && !isFormData ? { 'Content-Type': 'application/json' } : {}),
    ...options.headers,
  }
  if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
    if (!csrfToken) {
      const csrfResponse = await fetchApi(`${API_BASE}/auth/csrf`, { credentials: 'include' })
      const csrfPayload = await readPayload(csrfResponse)
      if (!csrfResponse.ok) throw responseError(csrfResponse, csrfPayload, '/auth/csrf')
      csrfToken = csrfPayload.token
    }
    headers['X-XSRF-TOKEN'] = csrfToken
  }

  const response = await fetchApi(`${API_BASE}${path}`, {
    ...fetchOptions,
    method,
    credentials: 'include',
    headers,
  })

  if (response.ok && (path === '/users/login' || path === '/auth/remembered-login' || path === '/auth/logout')) csrfToken = null
  if (response.status === 204) return null

  const payload = response.ok && responseType === 'blob'
    ? await response.blob()
    : await readPayload(response)

  if (!response.ok) throw responseError(response, payload, path)

  if (path === '/auth/csrf') csrfToken = payload.token

  return payload
}
