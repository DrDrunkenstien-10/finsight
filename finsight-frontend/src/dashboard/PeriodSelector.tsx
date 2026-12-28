import { useSearchParams } from 'react-router'
import { FormField } from '@/components/FormField'
import { SelectField } from '@/components/SelectField'
import { NativeSelectOption } from '@/components/ui/native-select'
import { formatDate, todayIso } from '@/lib/date'
import { type Period, type PeriodKind, periodParams, readPeriod } from './period'

const YEARS_BACK = 10

const monthNames = Array.from({ length: 12 }, (_, month) =>
  new Date(2000, month).toLocaleString('en-IN', { month: 'long' }),
)

/** Chooses the period of the summary (DASH-2). It is in the URL, so that Back and reloading keep it. */
export function PeriodSelector({ period: { kind, range } }: { period: Period }) {
  const [params, setParams] = useSearchParams()
  const change = (next: Record<string, string>) => setParams(next, { replace: true })

  const customDate = (name: 'from' | 'to') => ({
    type: 'date',
    value: params.get(name) ?? '',
    onChange: (event: { target: { value: string } }) =>
      change({ ...Object.fromEntries(params), [name]: event.target.value }),
  })
  const complete = !!params.get('from') && !!params.get('to')

  return (
    <div className="mb-6 grid gap-2">
      <div className="grid grid-cols-2 gap-4 md:grid-cols-[repeat(3,12rem)]">
        <div className="max-md:col-span-2">
          <SelectField
            label="Period"
            value={kind}
            onChange={(event) =>
              change(
                periodParams(
                  event.target.value as PeriodKind,
                  range ?? readPeriod(new URLSearchParams()).range!,
                ),
              )
            }
          >
            <NativeSelectOption value="this-month">This month</NativeSelectOption>
            <NativeSelectOption value="last-month">Last month</NativeSelectOption>
            <NativeSelectOption value="month">Choose a month</NativeSelectOption>
            <NativeSelectOption value="this-year">This financial year</NativeSelectOption>
            <NativeSelectOption value="custom">Custom range</NativeSelectOption>
          </SelectField>
        </div>
        {kind === 'month' && range && (
          <MonthFields
            month={range.from.slice(0, 7)}
            onChange={(month) => change({ period: kind, month })}
          />
        )}
        {kind === 'custom' && (
          <>
            <div className="max-[28rem]:col-span-2">
              <FormField label="From" {...customDate('from')} />
            </div>
            <div className="max-[28rem]:col-span-2">
              <FormField
                label="To"
                {...customDate('to')}
                error={!range && complete ? 'Must not be before the start date' : undefined}
              />
            </div>
          </>
        )}
      </div>
      <p className="text-sm text-muted-foreground tabular-nums">
        {range
          ? `${formatDate(range.from)} – ${formatDate(range.to)}`
          : !complete && 'Choose both dates to see this period.'}
      </p>
    </div>
  )
}

/** Two dropdowns, because Firefox and Safari on the desktop have no month picker. */
function MonthFields({ month, onChange }: { month: string; onChange: (month: string) => void }) {
  const [year, monthOfYear] = month.split('-')
  const currentYear = Number(todayIso().slice(0, 4))
  const years = Array.from({ length: YEARS_BACK + 1 }, (_, back) => String(currentYear - back))
  // The URL can name any year.
  if (!years.includes(year)) years.push(year)

  return (
    <>
      <SelectField
        label="Month"
        value={monthOfYear}
        onChange={(event) => onChange(`${year}-${event.target.value}`)}
      >
        {monthNames.map((name, index) => (
          <NativeSelectOption key={name} value={String(index + 1).padStart(2, '0')}>
            {name}
          </NativeSelectOption>
        ))}
      </SelectField>
      <SelectField
        label="Year"
        value={year}
        onChange={(event) => onChange(`${event.target.value}-${monthOfYear}`)}
      >
        {years.map((option) => (
          <NativeSelectOption key={option} value={option}>
            {option}
          </NativeSelectOption>
        ))}
      </SelectField>
    </>
  )
}
