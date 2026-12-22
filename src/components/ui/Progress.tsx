export function ProgressBar({
  value,
  label,
  accent,
  ariaLabel,
}: {
  value: number
  label?: string
  accent?: string
  /** Names the bar when no visible label is shown. */
  ariaLabel?: string
}) {
  const pct = Math.max(0, Math.min(100, value))
  return (
    <div className="w-full">
      {label && (
        <div className="mb-1.5 flex justify-between gap-3 text-[13px] text-[var(--text-muted)]">
          <span>{label}</span>
          <span className="tabular-nums">{pct}%</span>
        </div>
      )}
      <div
        className="h-1.5 overflow-hidden rounded-full bg-[color-mix(in_srgb,var(--text-faint)_18%,transparent)]"
        role="progressbar"
        aria-label={label ?? ariaLabel ?? 'Progress'}
        aria-valuenow={pct}
        aria-valuemin={0}
        aria-valuemax={100}
      >
        <div
          className="h-full rounded-full transition-[width] duration-300"
          style={{ width: `${pct}%`, background: accent ?? 'var(--accent)' }}
        />
      </div>
    </div>
  )
}
