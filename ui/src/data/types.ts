/** Public article metadata consumed by list and detail views. */
export interface Article {
  slug: string
  title: string
  summary: string
  publishedAt: string // 'YYYY-MM-DD' or 'YYYY-MM-DD HH:mm:ss'
  tags: string[]
  coverUrl?: string
  pinned: boolean
  readingMinutes: number
}

export interface ArticleBody {
  slug: string
  content: string
}

/** Detail-view payload: metadata plus the Markdown source it renders. */
export interface ArticleDetail {
  article: Article
  body: ArticleBody
}

export interface Frontmatter {
  title?: string
  slug?: string
  date?: string
  summary?: string
  tags?: string[]
  cover?: string
  pinned?: boolean
  readingMinutes?: number
}

export interface ParsedMarkdown {
  frontmatter: Frontmatter
  body: string
}
