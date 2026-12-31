<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ARTICLES_PER_PAGE, useArticlesStore } from '../stores/articles'

const articlesStore = useArticlesStore()
const {
  articles,
  totalArticles,
  currentPage,
  totalPages,
  listStatus,
} = storeToRefs(articlesStore)

const sectionRef = ref<HTMLElement | null>(null)

const rowNumber = (index: number) =>
  String((currentPage.value - 1) * ARTICLES_PER_PAGE + index + 1).padStart(2, '0')

const goToPage = async (page: number) => {
  if (page === currentPage.value) return
  await articlesStore.setPage(page)
  await nextTick()
  const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  sectionRef.value?.scrollIntoView({ behavior: reduceMotion ? 'auto' : 'smooth', block: 'start' })
}
</script>

<template>
  <section ref="sectionRef" class="article-index" aria-label="文章目录" @dblclick.stop>
    <header class="section-heading">
      <div class="heading-group">
        <h2 class="section-title">杂记</h2>
        <span class="section-sub">Notes &amp; Essays</span>
      </div>
      <span v-if="listStatus === 'ready'" class="section-meta tabular-nums">
        {{ String(totalArticles).padStart(2, '0') }} 篇
      </span>
    </header>

    <p v-if="listStatus === 'loading'" class="list-status">文章加载中…</p>

    <div v-else-if="listStatus === 'error'" class="list-status">
      <span>文章加载失败</span>
      <button type="button" class="retry-button" @click="articlesStore.loadArticles(true)">重试</button>
    </div>

    <p v-else-if="listStatus === 'ready' && articles.length === 0" class="list-status">
      什么都没有留下
    </p>

    <template v-else>
      <ol class="article-rows">
        <li v-for="(article, i) in articles" :key="article.slug" class="article-item">
          <RouterLink
            :to="{ name: 'article-detail', params: { slug: article.slug } }"
            class="article-row"
            :aria-label="`阅读：${article.title}`"
          >
            <span class="article-num tabular-nums">{{ rowNumber(i) }}</span>

            <div class="article-body">
              <div class="article-head">
                <h3 class="article-title">{{ article.title }}</h3>
                <span class="article-date tabular-nums">{{ article.publishedAt.slice(0, 10) }}</span>
              </div>
              <p v-if="article.summary" class="article-summary">{{ article.summary }}</p>
              <div v-if="article.tags.length || article.pinned" class="article-meta">
                <span v-if="article.pinned" class="meta-pin">置顶</span>
                <span v-for="tag in article.tags" :key="tag" class="meta-tag"># {{ tag }}</span>
              </div>
            </div>

            <div v-if="article.coverUrl" class="article-thumb" aria-hidden="true">
              <img
                :src="article.coverUrl"
                alt=""
                class="article-thumb-img"
                loading="lazy"
                draggable="false"
              />
            </div>
          </RouterLink>
        </li>
      </ol>

      <nav v-if="totalPages > 1" class="pager" aria-label="文章分页">
        <button
          type="button"
          class="pager-step"
          :disabled="currentPage <= 1"
          @click="goToPage(currentPage - 1)"
        >
          上一页
        </button>
        <div class="pager-pages">
          <button
            v-for="page in totalPages"
            :key="page"
            type="button"
            class="pager-page tabular-nums"
            :class="{ 'is-current': page === currentPage }"
            :aria-current="page === currentPage ? 'page' : undefined"
            :aria-label="`第 ${page} 页`"
            @click="goToPage(page)"
          >
            {{ page }}
          </button>
        </div>
        <button
          type="button"
          class="pager-step"
          :disabled="currentPage >= totalPages"
          @click="goToPage(currentPage + 1)"
        >
          下一页
        </button>
      </nav>
    </template>
  </section>
</template>

<style scoped>
.article-index {
  min-width: 0;
  scroll-margin-top: calc(58px + var(--space-6));
}

.section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding-bottom: var(--space-3);
  border-bottom: 1px solid var(--color-border-strong);
  transition: border-color var(--duration-base) ease;
}

.heading-group {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}

.section-title {
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 600;
  line-height: 1.25;
  color: var(--color-text);
  letter-spacing: 0.04em;
}

.section-sub {
  color: var(--color-text-faint);
  font-size: 12px;
  line-height: 1.25;
  letter-spacing: 0.04em;
}

.section-meta {
  color: var(--color-text-faint);
  font-size: 12px;
}

.list-status {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-8) 0;
  color: var(--color-text-faint);
  font-size: 13.5px;
}

.retry-button {
  padding: 3px var(--space-3);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-text-muted);
  font-size: 12px;
  cursor: pointer;
}

.retry-button:hover {
  border-color: var(--color-border-strong);
  color: var(--color-text);
}

.article-rows {
  display: flex;
  flex-direction: column;
}

.article-item {
  border-bottom: 1px solid var(--color-border);
  transition: border-color var(--duration-base) ease;
}

.article-row {
  display: flex;
  align-items: flex-start;
  gap: var(--space-4);
  padding: var(--space-5) var(--space-2);
  transition:
    transform var(--duration-fast) var(--ease-out),
    background-color var(--duration-fast) ease;
}

.article-row:hover {
  transform: translateX(3px);
}

.article-row:hover .article-title {
  color: var(--color-primary);
}

.article-row:focus-visible {
  outline: 2px solid var(--color-focus-ring);
  outline-offset: 2px;
  border-radius: var(--radius-xs);
}

.article-num {
  display: inline-flex;
  align-items: center;
  height: 24px;
  color: var(--color-text-faint);
  font-size: 12px;
  line-height: 1;
  flex-shrink: 0;
}

.article-body {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  gap: var(--space-2);
  min-width: 0;
}

.article-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  min-height: 24px;
}

.article-title {
  font-family: var(--font-serif);
  font-size: 16.5px;
  font-weight: 600;
  line-height: 24px;
  color: var(--color-text);
  transition: color var(--duration-fast) ease;
}

.article-date {
  flex-shrink: 0;
  color: var(--color-text-faint);
  font-size: 12px;
  line-height: 1;
}

.article-summary {
  color: var(--color-text-muted);
  font-size: 13.5px;
  line-height: 1.65;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.article-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  margin-top: var(--space-1);
}

.meta-pin {
  padding: 1px 7px;
  border-radius: var(--radius-xs);
  background: var(--color-accent-warm-soft);
  color: var(--color-accent-warm);
  font-size: 11px;
}

.meta-tag {
  color: var(--color-text-faint);
  font-size: 11.5px;
}

.article-thumb {
  width: 84px;
  aspect-ratio: 4 / 3;
  flex-shrink: 0;
  border-radius: var(--radius-xs);
  border: 1px solid var(--color-border);
  background: var(--color-surface-muted);
  overflow: hidden;
}

.article-thumb-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.pager {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  padding-top: var(--space-6);
}

.pager-pages {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
}

.pager-step,
.pager-page {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-text-muted);
  font-size: 12px;
  cursor: pointer;
  transition:
    background-color var(--duration-fast) ease,
    border-color var(--duration-fast) ease,
    color var(--duration-fast) ease;
}

.pager-step {
  padding: 3px var(--space-3);
}

.pager-page {
  min-width: 26px;
  height: 26px;
  padding: 0 var(--space-2);
}

.pager-step:hover:not(:disabled),
.pager-page:hover {
  border-color: var(--color-border-strong);
  color: var(--color-text);
}

.pager-page.is-current {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.pager-step:disabled {
  opacity: 0.45;
  cursor: default;
}

.pager-step:focus-visible,
.pager-page:focus-visible {
  outline: 2px solid var(--color-focus-ring);
  outline-offset: 2px;
}

@media (max-width: 767px) {
  .article-row {
    gap: var(--space-3);
    padding: var(--space-4) 0;
  }

  .article-head {
    flex-direction: column;
    gap: 2px;
  }

  .article-thumb {
    width: 68px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .article-row:hover {
    transform: none;
  }
}
</style>
