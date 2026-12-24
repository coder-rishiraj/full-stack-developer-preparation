import { Link } from 'react-router-dom'
import { WalkthroughLink } from '@/components/dsa/WalkthroughLink'
import { DsaStatusBadge, DsaStatusIcon } from '@/components/ui/Badge'
import { ROADMAP, ROADMAP_LEVELS, type RoadmapLevel } from '@/content/problems'
import type { DsaProblem, DsaStatus } from '@/domain/types'

const LEVEL_LABEL = Object.fromEntries(ROADMAP_LEVELS.map((l) => [l.id, l.label])) as Record<RoadmapLevel, string>
const LEVEL_COLOR: Record<RoadmapLevel, string> = {
  beginner: 'text-[var(--success)]',
  easy: 'text-[var(--success)]',
  medium: 'text-[var(--warning)]',
  hard: 'text-[var(--danger)]',
  'very-hard': 'text-[var(--danger)]',
}

/** Roadmap level with the score; the source's own difficulty goes in the tooltip. */
export function LevelTag({ problem }: { problem: DsaProblem }) {
  const entry = ROADMAP[problem.id]
  if (!entry) return <span className="text-xs text-[var(--text-faint)]">—</span>
  const source = problem.difficulty === 'unknown' ? '' : `LeetCode ${problem.difficulty}; `
  return (
    <span className={`whitespace-nowrap text-[13px] ${LEVEL_COLOR[entry.level]}`} title={`${source}${entry.basis}`}>
      {LEVEL_LABEL[entry.level]} <span className="tabular-nums text-[var(--text-faint)]">{entry.score.toFixed(1)}</span>
    </span>
  )
}

/** One problem in the Roadmap and Practice views. `note` is a second line under the name. */
export function ProblemRow({ problem, status, note }: { problem: DsaProblem; status: DsaStatus; note?: string }) {
  return (
    <li data-problem-id={problem.id} className="relative flex items-center gap-3 px-4 py-2 text-sm transition-colors hover:bg-[var(--bg-sunken)] md:px-5">
      <DsaStatusIcon status={status} />
      <span className="flex min-w-0 flex-1 flex-wrap items-center gap-x-4 gap-y-0.5">
        <span className="min-w-0 flex-1 basis-52">
          {/* This link covers the whole row; the walkthrough link sits above it. */}
          <Link
            className="font-medium text-[var(--text)] after:absolute after:inset-0 hover:text-[var(--accent)]"
            to={`/dsa/${problem.id}`}
          >
            {problem.name}
          </Link>
          <WalkthroughLink problem={problem} className="relative z-[1] ml-2" />
          {note && <span className="block text-xs text-[var(--text-faint)]">{note}</span>}
        </span>
        <span className="flex items-center gap-x-4 max-sm:w-full">
          {status !== 'not_attempted' && <DsaStatusBadge status={status} />}
          <span className="text-[13px] text-[var(--text-faint)] sm:w-16">{problem.source === 'cses' ? 'CSES' : 'NeetCode'}</span>
          <span className="relative sm:w-24">
            <LevelTag problem={problem} />
          </span>
        </span>
      </span>
    </li>
  )
}
