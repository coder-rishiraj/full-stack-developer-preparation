import { Link } from 'react-router-dom'
import { WALKTHROUGH_ANCHOR, hasProblemPage } from '@/content/problem-pages'
import { Icon } from '@/components/ui/Icon'
import type { DsaProblem } from '@/domain/types'

/**
 * Opens the problem page with the walkthrough already revealed. The problem's name links to the
 * same page in practice mode, where the walkthrough stays hidden. Renders nothing without one.
 */
export function WalkthroughLink({ problem, className = '' }: { problem: DsaProblem; className?: string }) {
  if (!hasProblemPage(problem.id)) return null
  return (
    <Link
      to={`/dsa/${problem.id}#${WALKTHROUGH_ANCHOR}`}
      aria-label={`Walkthrough: ${problem.name}`}
      title="Open the full walkthrough, with the solution"
      className={`inline-flex items-center gap-1 whitespace-nowrap py-0.5 align-middle text-xs font-medium text-[var(--accent)] underline-offset-2 hover:underline ${className}`}
    >
      <Icon name="book" size={13} />
      walkthrough
    </Link>
  )
}
