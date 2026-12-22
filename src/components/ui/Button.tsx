import type { ButtonHTMLAttributes, PropsWithChildren } from 'react'

const variants = {
  primary: 'bg-[var(--accent)] text-[var(--accent-contrast)] hover:bg-[var(--accent-hover)]',
  secondary:
    'border border-[var(--border-strong)] bg-[var(--bg-elevated)] text-[var(--text)] hover:bg-[var(--bg-muted)]',
  ghost: 'text-[var(--text-muted)] hover:bg-[var(--bg-muted)] hover:text-[var(--text)]',
  danger: 'border border-[var(--danger)] text-[var(--danger)] hover:bg-[color-mix(in_srgb,var(--danger)_10%,transparent)]',
} as const

const sizes = {
  sm: 'min-h-8 px-3 py-1 text-[13px]',
  md: 'min-h-9 px-3.5 py-1.5 text-sm',
  lg: 'min-h-10 px-4 py-2 text-sm',
} as const

type Look = { variant?: keyof typeof variants; size?: keyof typeof sizes }

/** Button styling for elements that are not buttons, such as links. */
export function buttonClass({ variant = 'secondary', size = 'md' }: Look = {}, className = '') {
  return `inline-flex items-center justify-center gap-1.5 rounded-lg font-medium transition-colors disabled:cursor-not-allowed disabled:opacity-50 ${variants[variant]} ${sizes[size]} ${className}`
}

type Props = PropsWithChildren<ButtonHTMLAttributes<HTMLButtonElement> & Look>

export function Button({ variant, size, className = '', children, ...rest }: Props) {
  return (
    <button className={buttonClass({ variant, size }, className)} {...rest}>
      {children}
    </button>
  )
}
