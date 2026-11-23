import { useMemo, useState } from 'react'

/**
 * Code folding for lesson snippets. Wrap the parts a reader does not need to focus on in
 *
 *   // @fold optional label
 *   ...setup code...
 *   // @endfold
 *
 * (`#` or `--` comments work too). Folded regions start collapsed behind a clickable `⋯` row;
 * the marker lines themselves are never shown. The code still runs and copies in full.
 */
const START = /^\s*(?:\/\/|#|--)\s*@fold\b\s*(.*)$/
const END = /^\s*(?:\/\/|#|--)\s*@endfold\b/

export function hasFolds(source: string) {
  return source.split('\n').some((l) => START.test(l))
}

/** The code with fold marker lines removed (for Copy). */
export function stripFoldMarkers(source: string) {
  return source
    .split('\n')
    .filter((l) => !START.test(l) && !END.test(l))
    .join('\n')
}

type Segment =
  | { kind: 'code'; html: string }
  | { kind: 'fold'; html: string; label: string; indent: string; lines: number }

function segment(source: string, html: string): Segment[] {
  const src = source.split('\n')
  const out = html.split('\n')
  if (src.length !== out.length) return [{ kind: 'code', html }]
  const segs: Segment[] = []
  let buf: string[] = []
  let fold: { label: string; indent: string; lines: string[] } | null = null
  const flush = () => {
    if (buf.length) segs.push({ kind: 'code', html: buf.join('\n') + '\n' })
    buf = []
  }
  src.forEach((line, i) => {
    const start = !fold && START.exec(line)
    if (start) {
      flush()
      fold = { label: start[1].trim(), indent: line.match(/^\s*/)![0], lines: [] }
    } else if (fold && END.test(line)) {
      const f: { label: string; indent: string; lines: string[] } = fold
      segs.push({ kind: 'fold', html: f.lines.join('\n') + '\n', label: f.label, indent: f.indent, lines: f.lines.length })
      fold = null
    } else if (fold) {
      ;(fold as { lines: string[] }).lines.push(out[i])
    } else {
      buf.push(out[i])
    }
  })
  if (fold) buf.push(...(fold as { lines: string[] }).lines)
  flush()
  return segs
}

export function FoldableCode({ source, html, language }: { source: string; html: string; language: string }) {
  const segs = useMemo(() => segment(source, html), [source, html])
  const [open, setOpen] = useState<Record<number, boolean>>({})
  const toggle = (i: number) => setOpen((o) => ({ ...o, [i]: !o[i] }))

  return (
    <code className={`hljs language-${language}`}>
      {segs.map((s, i) => {
        if (s.kind === 'code') return <span key={i} dangerouslySetInnerHTML={{ __html: s.html }} />
        const expanded = !!open[i]
        const what = s.label || `${s.lines} line${s.lines === 1 ? '' : 's'}`
        return (
          <span key={i} className={`cd-fold${expanded ? ' cd-fold-open' : ''}`}>
            <button
              type="button"
              className="cd-fold-toggle"
              onClick={() => toggle(i)}
              aria-expanded={expanded}
              title={expanded ? 'Collapse' : 'Show hidden code'}
            >
              {s.indent}
              <span className="cd-fold-chevron" aria-hidden>
                {expanded ? '⌄' : '›'}
              </span>{' '}
              <span className="cd-fold-label">{expanded ? what : `${what} ⋯`}</span>
            </button>
            {'\n'}
            {expanded && <span className="cd-fold-body" dangerouslySetInnerHTML={{ __html: s.html }} />}
          </span>
        )
      })}
    </code>
  )
}
