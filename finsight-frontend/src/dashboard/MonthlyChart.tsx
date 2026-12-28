import { format, parseISO } from 'date-fns'
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  type TooltipContentProps,
  XAxis,
  YAxis,
} from 'recharts'
import { formatPaise, formatPaiseShort } from '@/lib/money'
import type { MonthlyTotals } from './dashboardQueries'

const tick = { fill: 'var(--muted-foreground)', fontSize: 12 }

/** In a file of its own, so that the chart library loads after the rest of the page (PERF-3). */
export default function MonthlyChart({ totals }: { totals: MonthlyTotals[] }) {
  return (
    <ResponsiveContainer width="100%" height={260}>
      <BarChart data={totals} barGap={2} maxBarSize={24} margin={{ top: 8, right: 0, bottom: 0 }}>
        <CartesianGrid vertical={false} stroke="var(--border)" />
        <XAxis
          dataKey="month"
          tickFormatter={(month: string) => format(parseISO(month), 'MMM')}
          tick={tick}
          tickLine={false}
          axisLine={{ stroke: 'var(--border)' }}
        />
        <YAxis
          tickFormatter={formatPaiseShort}
          tick={tick}
          tickLine={false}
          axisLine={false}
          width="auto"
        />
        <Tooltip
          content={MonthTooltip}
          cursor={{ fill: 'var(--muted)', stroke: 'none' }}
          isAnimationActive={false}
        />
        <Bar
          dataKey="income"
          fill="var(--chart-1)"
          radius={[4, 4, 0, 0]}
          isAnimationActive={false}
        />
        <Bar
          dataKey="expenses"
          fill="var(--chart-2)"
          radius={[4, 4, 0, 0]}
          isAnimationActive={false}
        />
      </BarChart>
    </ResponsiveContainer>
  )
}

function MonthTooltip({ active, payload }: TooltipContentProps) {
  const totals = payload?.[0]?.payload as MonthlyTotals | undefined
  if (!active || !totals) return null
  return (
    <div className="grid gap-1 rounded-lg border bg-popover px-3 py-2 text-xs text-popover-foreground shadow-md">
      <p className="text-muted-foreground">{format(parseISO(totals.month), 'MMMM yyyy')}</p>
      <TooltipRow label="Income" amount={totals.income} color="bg-chart-1" />
      <TooltipRow label="Expenses" amount={totals.expenses} color="bg-chart-2" />
    </div>
  )
}

function TooltipRow({ label, amount, color }: { label: string; amount: number; color: string }) {
  return (
    <p className="flex items-center gap-2">
      <span aria-hidden className={`h-0.5 w-3 ${color}`} />
      <span className="text-muted-foreground">{label}</span>
      <span className="ml-auto pl-3 font-medium tabular-nums">{formatPaise(amount)}</span>
    </p>
  )
}
