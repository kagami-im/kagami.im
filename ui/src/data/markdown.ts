import MarkdownIt from 'markdown-it'

// html:false drops raw HTML in the source; content renders as markdown only.
const md = new MarkdownIt({ html: false, linkify: true, breaks: true })

export function renderMarkdown(source: string): string {
  return md.render(source ?? '')
}
