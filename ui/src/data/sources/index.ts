import type { Article, ArticleDetail } from '../types'
import { backendEnabled } from '../../config'
import { getLocalArticleBody, listLocalArticles } from './local'
import { fetchRemotePage, getRemoteArticleDetail } from './remote'

function newestFirst(a: Article, b: Article): number {
  if (a.pinned !== b.pinned) return a.pinned ? -1 : 1
  return b.publishedAt.localeCompare(a.publishedAt)
}

export interface ArticlePage {
  articles: Article[]
  total: number
  page: number
  totalPages: number
}

export async function getArticlePage(page: number, pageSize: number): Promise<ArticlePage> {
  return backendEnabled
    ? getRemoteArticlePage(page, pageSize)
    : getLocalArticlePage(page, pageSize)
}

async function getRemoteArticlePage(page: number, pageSize: number): Promise<ArticlePage> {
  const remote = await fetchRemotePage(page, pageSize)
  const totalPages = Math.max(1, Math.ceil(remote.total / pageSize))
  if (page > totalPages) {
    // The published list shrank since the pager was rendered; load the new last page.
    return getRemoteArticlePage(totalPages, pageSize)
  }
  return { articles: remote.items, total: remote.total, page, totalPages }
}

function getLocalArticlePage(page: number, pageSize: number): ArticlePage {
  const local = listLocalArticles().sort(newestFirst)
  const totalPages = Math.max(1, Math.ceil(local.length / pageSize))
  const safePage = Math.min(Math.max(1, page), totalPages)
  const start = (safePage - 1) * pageSize
  return {
    articles: local.slice(start, start + pageSize),
    total: local.length,
    page: safePage,
    totalPages,
  }
}

export async function getArticleDetail(slug: string): Promise<ArticleDetail | null> {
  if (backendEnabled) {
    return getRemoteArticleDetail(slug)
  }
  const local = listLocalArticles().find((article) => article.slug === slug)
  if (!local) {
    return null
  }
  return { article: local, body: getLocalArticleBody(slug) ?? { slug, content: '' } }
}

export type { Article, ArticleBody, ArticleDetail } from '../types'
