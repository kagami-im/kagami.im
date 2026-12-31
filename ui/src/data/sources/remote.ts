import { ApiError, ErrorCode } from '../api/client'
import { fetchPostDetail, fetchPosts, type PostDetail, type PostSummary } from '../api/posts'
import type { Article, ArticleDetail } from '../types'

/** Backend emits ISO-8601 instants with offset; the views render `YYYY-MM-DD` in local time. */
function formatPublishedDate(value: string): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) {
    return value.slice(0, 10)
  }
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

// Numeric ids resolve through /api/posts/{slugOrId}, so slug-less posts still get a routable key.
function toArticle(post: PostSummary | PostDetail): Article {
  return {
    slug: post.slug ?? String(post.id),
    title: post.title,
    summary: post.summary ?? '',
    publishedAt: formatPublishedDate(post.publishedAt),
    tags: post.tags.map((tag) => tag.name),
    coverUrl: post.coverUrl ?? undefined,
    pinned: post.pinned === true,
    readingMinutes: post.readingMinutes ?? 1,
  }
}

export async function fetchRemotePage(
  page: number,
  size: number
): Promise<{ items: Article[]; total: number }> {
  const response = await fetchPosts(page, size)
  return { items: response.items.map(toArticle), total: response.total }
}

export async function getRemoteArticleDetail(slug: string): Promise<ArticleDetail | null> {
  try {
    const detail = await fetchPostDetail(slug)
    return {
      article: toArticle(detail),
      body: { slug, content: detail.content ?? '' },
    }
  } catch (e) {
    if (e instanceof ApiError && e.code === ErrorCode.POST_NOT_FOUND) {
      return null
    }
    throw e
  }
}
