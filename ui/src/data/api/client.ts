import { readStorage } from '../../utils/storage'

export const AUTH_TOKEN_KEY = 'kagami-ui:auth-token'

// VITE_* is inlined at build time; unset falls back to the local backend in dev and the deployed one otherwise.
const fallbackBaseUrl = import.meta.env.DEV ? 'http://localhost:8080' : 'https://backend.kagami.im'
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || fallbackBaseUrl).replace(/\/$/, '')

/** Mirrors backend ErrorCode.java (1xxxx user/auth, 2xxxx post, 9xxxx common). */
export const ErrorCode = {
  SUCCESS: 200,
  INVALID_CREDENTIALS: 10001,
  UNAUTHORIZED: 10002,
  USERNAME_EXISTS: 10004,
  POST_NOT_FOUND: 20001,
  VALIDATION_ERROR: 90002,
  TOO_MANY_REQUESTS: 90003,
} as const

/** Client-local failures use negative codes so they never collide with backend codes. */
const CLIENT_NETWORK_ERROR = -1
const CLIENT_PARSE_ERROR = -2

interface R<T> {
  code: number
  msg: string
  data: T
}

export class ApiError extends Error {
  readonly code: number
  readonly httpStatus: number
  readonly data: unknown

  constructor(code: number, message: string, httpStatus: number, data: unknown = null) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.httpStatus = httpStatus
    this.data = data
  }
}

const ERROR_MESSAGES: Record<number, string> = {
  [CLIENT_NETWORK_ERROR]: '网络连接失败，请稍后重试',
  [CLIENT_PARSE_ERROR]: '服务响应异常，请稍后重试',
  [ErrorCode.INVALID_CREDENTIALS]: '用户名或密码错误',
  [ErrorCode.UNAUTHORIZED]: '登录已过期，请重新登录',
  [ErrorCode.USERNAME_EXISTS]: '该用户名已被占用',
  [ErrorCode.POST_NOT_FOUND]: '文章不存在或已删除',
  [ErrorCode.VALIDATION_ERROR]: '输入内容不符合要求',
  [ErrorCode.TOO_MANY_REQUESTS]: '操作过于频繁，请稍后再试',
}

export function friendlyMessage(code: number, fallback: string): string {
  return ERROR_MESSAGES[code] ?? (fallback || '操作失败，请稍后重试')
}

let unauthorizedHandler: (() => void) | null = null

/** Registered by the auth store so a 10002 anywhere in the app clears the session. */
export function onUnauthorized(handler: () => void): void {
  unauthorizedHandler = handler
}

function authHeaders(): Record<string, string> {
  const token = readStorage(AUTH_TOKEN_KEY)
  return token ? { Authorization: `Bearer ${token}` } : {}
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  let response: Response
  try {
    response = await fetch(`${API_BASE_URL}/api${path}`, {
      ...options,
      headers: {
        ...authHeaders(),
        ...options.headers,
      },
    })
  } catch {
    throw new ApiError(CLIENT_NETWORK_ERROR, ERROR_MESSAGES[CLIENT_NETWORK_ERROR], 0)
  }

  let body: R<T>
  try {
    body = (await response.json()) as R<T>
  } catch {
    throw new ApiError(CLIENT_PARSE_ERROR, ERROR_MESSAGES[CLIENT_PARSE_ERROR], response.status)
  }

  if (body.code !== ErrorCode.SUCCESS || !response.ok) {
    // Both INVALID_CREDENTIALS (10001) and UNAUTHORIZED (10002) are HTTP 401;
    // only 10002 means the stored token is unusable.
    if (body.code === ErrorCode.UNAUTHORIZED) {
      unauthorizedHandler?.()
    }
    throw new ApiError(body.code, body.msg, response.status, body.data)
  }

  return body.data
}

export function get<T>(path: string): Promise<T> {
  return request<T>(path)
}

export function post<T>(path: string, payload: unknown): Promise<T> {
  return request<T>(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })
}
