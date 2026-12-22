import type { ReactNode } from 'react'

/** The same title block at the top of every page. */
export function PageHeader({
  eyebrow,
  title,
  children,
  actions,
}: {
  eyebrow?: ReactNode
  title: ReactNode
  /** The introduction under the title. */
  children?: ReactNode
  actions?: ReactNode
}) {
  return (
    <header className="flex flex-wrap items-end justify-between gap-x-8 gap-y-4">
      <div className="min-w-0 flex-1 basis-80">
        {eyebrow && <div className="mb-1.5 text-[13px] font-medium text-[var(--text-faint)]">{eyebrow}</div>}
        <h1 className="ui-title">{title}</h1>
        {children && <div className="ui-lead mt-2">{children}</div>}
      </div>
      {actions && <div className="flex shrink-0 flex-wrap items-center gap-2">{actions}</div>}
    </header>
  )
}
