import { get } from './client'

export interface PostTag {
  id: number
  name: string
}

export interface AuthorSummary {
  id: number
  username: string
  nickname: string
  avatarUrl: string | null
}

export interface PostSummary {
  id: number
  slug: string | null
  title: string
  summary: string | null
  coverUrl: string | null
  pinned: boolean | null
  readingMinutes: number | null
  publishedAt: string
  author: AuthorSummary | null
  tags: PostTag[]
}

export interface PostDetail extends PostSummary {
  content: string
  wordCount: number | null
  updatedAt: string
}

export interface PageResponse<T> {
  items: T[]
  total: number
  page: number
  size: number
}

export const fetchPosts = (page: number, size: number): Promise<PageResponse<PostSummary>> =>
  get(`/posts?page=${page}&size=${size}`)

export const fetchPostDetail = (slugOrId: string): Promise<PostDetail> =>
  get(`/posts/${encodeURIComponent(slugOrId)}`)
