import { get, post } from './client'

export interface LoginRequest {
  username: string
  password: string
}

export interface LoginResponse {
  accessToken: string
  expiresIn: number
}

export interface RegisterRequest {
  username: string
  password: string
  nickname?: string
}

export interface UserMe {
  id: number
  username: string
  nickname: string
  avatarUrl: string | null
}

export const login = (body: LoginRequest): Promise<LoginResponse> => post('/login', body)
export const register = (body: RegisterRequest): Promise<null> => post('/register', body)
export const fetchMe = (): Promise<UserMe> => get('/me')
