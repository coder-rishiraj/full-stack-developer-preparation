import type { TrackId } from '@/domain/types'

/** A track's letter in its own colour: the same mark wherever that track appears. */
export function TrackTile({ id, size = 20 }: { id: TrackId; size?: number }) {
  const color = `var(--track-${id.toLowerCase()})`
  return (
    <span
      aria-hidden
      className="grid shrink-0 place-items-center font-semibold leading-none"
      style={{
        width: size,
        height: size,
        borderRadius: Math.round(size * 0.28),
        fontSize: Math.round(size * 0.55),
        color: `color-mix(in srgb, ${color} 65%, var(--heading))`,
        background: `color-mix(in srgb, ${color} 14%, var(--bg-elevated))`,
      }}
    >
      {id}
    </span>
  )
}
