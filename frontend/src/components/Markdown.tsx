import ReactMarkdown from 'react-markdown'
import remarkMath from 'remark-math'
import rehypeKatex from 'rehype-katex'

/** Render Markdown + LaTeX ($...$ / $$...$$) cho câu hỏi, summary, feedback. */
export default function Markdown({ children, className = '' }: { children: string | null | undefined; className?: string }) {
  if (!children) return null
  return (
    <div className={`markdown-body ${className}`}>
      <ReactMarkdown remarkPlugins={[remarkMath]} rehypePlugins={[rehypeKatex]}>
        {children}
      </ReactMarkdown>
    </div>
  )
}
