import { defineStore } from 'pinia'
import { ref } from 'vue'
import type { Article } from '../data/types'
import { getArticleDetail, getArticlePage } from '../data/sources'

export type LoadStatus = 'idle' | 'loading' | 'ready' | 'error'
export type DetailStatus = LoadStatus | 'not-found'

export const ARTICLES_PER_PAGE = 10

export const useArticlesStore = defineStore('articles', () => {
  const articles = ref<Article[]>([])
  const totalArticles = ref(0)
  const listStatus = ref<LoadStatus>('idle')
  const currentPage = ref(1)
  const totalPages = ref(1)

  const selectedArticle = ref<Article | null>(null)
  const articleBody = ref('')
  const detailStatus = ref<DetailStatus>('idle')

  // Guard against out-of-order async responses when switching pages or posts quickly.
  let listRequestId = 0
  let detailRequestId = 0

  async function loadPage(page: number): Promise<void> {
    const requestId = ++listRequestId
    currentPage.value = Math.max(1, page)
    listStatus.value = 'loading'
    try {
      const result = await getArticlePage(currentPage.value, ARTICLES_PER_PAGE)
      if (requestId !== listRequestId) return
      articles.value = result.articles
      totalArticles.value = result.total
      totalPages.value = result.totalPages
      currentPage.value = Math.min(result.page, result.totalPages)
      listStatus.value = 'ready'
    } catch (e) {
      if (requestId !== listRequestId) return
      console.error('Articles load failed', e)
      listStatus.value = 'error'
    }
  }

  async function loadArticles(force = false): Promise<void> {
    if (!force && (listStatus.value === 'ready' || listStatus.value === 'loading')) {
      return
    }
    await loadPage(currentPage.value)
  }

  async function setPage(page: number): Promise<void> {
    const target = Math.min(Math.max(1, page), totalPages.value)
    if (target === currentPage.value && listStatus.value === 'ready') {
      return
    }
    await loadPage(target)
  }

  async function loadArticleBySlug(slug: string): Promise<void> {
    const requestId = ++detailRequestId
    detailStatus.value = 'loading'
    try {
      const detail = await getArticleDetail(slug)
      if (requestId !== detailRequestId) return

      if (!detail) {
        selectedArticle.value = null
        articleBody.value = ''
        detailStatus.value = 'not-found'
        return
      }

      selectedArticle.value = detail.article
      articleBody.value = detail.body.content || '_暂无正文。_'
      detailStatus.value = 'ready'
    } catch (e) {
      if (requestId !== detailRequestId) return
      console.error('Article detail load failed', e)
      selectedArticle.value = null
      articleBody.value = ''
      detailStatus.value = 'error'
    }
  }

  function clearArticle(): void {
    detailRequestId++
    selectedArticle.value = null
    articleBody.value = ''
    detailStatus.value = 'idle'
  }

  return {
    articles,
    totalArticles,
    listStatus,
    currentPage,
    totalPages,
    selectedArticle,
    articleBody,
    detailStatus,
    loadArticles,
    setPage,
    loadArticleBySlug,
    clearArticle,
  }
})
