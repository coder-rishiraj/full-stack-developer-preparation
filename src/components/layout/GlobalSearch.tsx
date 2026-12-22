import { useEffect, useId, useMemo, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { searchAll } from '@/lib/search'
import {
  ExecutionPriorityBadge,
  PriorityBadge,
  TrackBadge,
} from '@/components/ui/Badge'
import type { ExecutionPriority, Priority, TrackId } from '@/domain/types'
import { Icon } from '@/components/ui/Icon'
import { listCustomTopicsFromMap } from '@/domain/user-content'
import { useUserStore } from '@/stores/user-store'

function hrefForHit(type: string, id: string, topic?: string) {
  if (type === 'problem') return `/dsa/${id.replace('problem:', '')}`
  return `/topics/${topic ?? id.replace('topic:', '')}`
}

export function GlobalSearch() {
  const navigate = useNavigate()
  const listId = useId()
  const rootRef = useRef<HTMLDivElement>(null)
  const inputRef = useRef<HTMLInputElement>(null)
  const [query, setQuery] = useState('')
  const [open, setOpen] = useState(false)
  const [activeIndex, setActiveIndex] = useState(0)

  const customTopicsMap = useUserStore((s) => s.customTopics)
  const customTopics = useMemo(
    () => listCustomTopicsFromMap(customTopicsMap),
    [customTopicsMap],
  )
  const results = useMemo(
    () => (query.trim() ? searchAll(query, 12, customTopics) : []),
    [query, customTopics],
  )

  useEffect(() => {
    setActiveIndex(0)
    setOpen(query.trim().length > 0)
  }, [query])

  useEffect(() => {
    function onPointerDown(event: MouseEvent) {
      if (!rootRef.current?.contains(event.target as Node)) {
        setOpen(false)
      }
    }
    function onKeyDown(event: KeyboardEvent) {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        inputRef.current?.focus()
        setOpen(query.trim().length > 0)
      }
    }
    document.addEventListener('mousedown', onPointerDown)
    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('mousedown', onPointerDown)
      document.removeEventListener('keydown', onKeyDown)
    }
  }, [query])

  // Keep the highlighted result in view while moving with the arrow keys.
  useEffect(() => {
    if (!open) return
    document.getElementById(listId)?.querySelector('[aria-selected="true"]')?.scrollIntoView?.({ block: 'nearest' })
  }, [activeIndex, open, listId])

  function goTo(index: number) {
    const hit = results[index]
    if (!hit) return
    setQuery('')
    setOpen(false)
    navigate(hrefForHit(hit.type, hit.id, hit.topic))
  }

  return (
    <div ref={rootRef} className="relative min-w-0 max-w-xl flex-1">
      <Icon name="search" size={17} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-[var(--text-faint)]" />
      <input
        ref={inputRef}
        type="search"
        value={query}
        onChange={(event) => setQuery(event.target.value)}
        onFocus={() => {
          if (query.trim()) setOpen(true)
        }}
        onKeyDown={(event) => {
          if (event.key === 'Escape') {
            setOpen(false)
            inputRef.current?.blur()
            return
          }
          if (!open || results.length === 0) return
          if (event.key === 'ArrowDown') {
            event.preventDefault()
            setActiveIndex((index) => (index + 1) % results.length)
          } else if (event.key === 'ArrowUp') {
            event.preventDefault()
            setActiveIndex((index) => (index - 1 + results.length) % results.length)
          } else if (event.key === 'Enter') {
            event.preventDefault()
            goTo(activeIndex)
          }
        }}
        placeholder="Search topics & DSA…"
        aria-label="Search curriculum and DSA problems"
        aria-controls={listId}
        aria-expanded={open}
        aria-autocomplete="list"
        className="h-9 w-full rounded-lg border border-[var(--border)] text-ellipsis bg-[var(--bg)] pl-9 pr-3 text-sm transition-colors hover:border-[var(--border-strong)] focus:border-[var(--accent)] focus:bg-[var(--bg-elevated)] sm:pr-12"
      />
      {!query && (
        <kbd className="pointer-events-none absolute right-2.5 top-1/2 hidden -translate-y-1/2 rounded border border-[var(--border)] bg-[var(--bg-elevated)] px-1.5 font-[family-name:var(--font-ui)] text-[11px] leading-5 text-[var(--text-faint)] sm:block">
          ⌘K
        </kbd>
      )}

      {open && (
        <div
          id={listId}
          role="listbox"
          className="absolute left-0 right-0 top-full z-50 cd-scroll mt-2 max-h-[min(28rem,70vh)] overflow-y-auto rounded-xl border border-[var(--border)] bg-[var(--bg-elevated)] p-1.5 shadow-[var(--shadow-float)] max-sm:fixed max-sm:inset-x-3 max-sm:top-14"
        >
          {results.length === 0 ? (
            <p className="px-3 py-6 text-center text-sm text-[var(--text-muted)]">No matches.</p>
          ) : (
            <ul>
              {results.map((hit, index) => {
                const href = hrefForHit(hit.type, hit.id, hit.topic)
                const active = index === activeIndex
                return (
                  <li key={hit.id} role="option" aria-selected={active}>
                    <Link
                      to={href}
                      className={`block rounded-lg px-3 py-2 text-sm hover:bg-[var(--bg-muted)] ${
                        active ? 'bg-[var(--bg-muted)]' : ''
                      }`}
                      onMouseEnter={() => setActiveIndex(index)}
                      onClick={() => {
                        setQuery('')
                        setOpen(false)
                      }}
                    >
                      <div className="font-medium text-[var(--heading)]">{hit.title}</div>
                      <div className="truncate text-xs text-[var(--text-muted)]">
                        …{hit.context}…
                      </div>
                      <div className="mt-1.5 flex flex-wrap items-center gap-1.5">
                        <span className="mr-0.5 text-xs capitalize text-[var(--text-faint)]">
                          {hit.type}
                          {hit.topic?.startsWith('custom-') ? ' · custom' : ''}
                        </span>
                        {hit.track && <TrackBadge track={hit.track as TrackId} />}
                        {hit.tier && <PriorityBadge priority={hit.tier as Priority} />}
                        {hit.executionPriority && (
                          <ExecutionPriorityBadge
                            priority={hit.executionPriority as ExecutionPriority}
                          />
                        )}
                      </div>
                    </Link>
                  </li>
                )
              })}
            </ul>
          )}
        </div>
      )}
    </div>
  )
}
